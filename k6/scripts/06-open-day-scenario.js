// scripts/06-open-day-scenario.js
// ------------------------------------------------------------
// 목적:
// - "예약 오픈 날" 학생 행동을 실제 프론트(seatOps-FE-before) 호출 순서 그대로 재현합니다.
// - 05와 달리 로그인도 측정하고, 오픈 전 새로고침은 프론트가 실제로 부르는 홈 API(목록 + 내 예약)로 합니다.
//
// 학생 1명(VU 1개)의 하루:
//   1) 오픈 3분 전부터 오픈 직전 사이 아무 때나 로그인 (POST /login, BCrypt 검증)
//   2) 홈 진입 후 오픈될 때까지 1~3초마다 홈 새로고침 (GET /api/lectures/list + GET /api/reservations/myRV 동시)
//      - 프론트는 목록의 reservationStatus가 OPEN이 아니면 예약 화면에 들어가지 못한다 (ClassCt.jsx)
//   3) 오픈 시각(reservationOpenAt)이 되는 순간 모든 학생이 밀리초 단위로 동시에 홈 새로고침
//   4) OPEN이면 예약 화면 진입 (GET /api/lectures/{id}) -> 좌석 선택 -> POST /api/reservations
//      - 학생 0~9번(CONTESTED_COUNT명)은 모두 같은 좌석(LT-001)을 누른다 -> 첫 시도는 1명만 성공해야 한다
//      - 나머지 학생은 서로 겹치지 않는 좌석을 하나씩 정해서 누른다 -> 충돌이 나면 인프라 문제가 아니라 버그다
//   5) "이미 예약된 좌석"이면 프론트처럼 예약 화면을 다시 불러와 빈 좌석으로 재시도
//      - 재시도 좌석은 다른 학생에게 배정되지 않은 좌석 중에서 고른다 (배정 좌석을 뺏어 엉뚱한 충돌을 만들지 않도록)
//   6) 성공하면 프론트처럼 홈으로 돌아가 내 좌석을 확인 (목록 + 내 예약)
//
// 실행 (권장: 시드/락지표/DB 정합성 검증/REPORT.md 기록까지 한 번에):
//   .\k6\run-open-day.ps1 -Students 60 -Seats 120 -SqlLabel on
// ------------------------------------------------------------

import http from 'k6/http';
import { sleep } from 'k6';
import exec from 'k6/execution';
import { Counter, Trend } from 'k6/metrics';
import {
    createReservation,
    getActuatorMetric,
    getLectureById,
    login,
    parseSeats,
    reloadHome,
} from '../lib/client.js';
import { MAX_RESERVE_RETRY } from '../lib/config.js';
import { createSummaryHandler } from '../lib/summary.js';

const STUDENTS = Number(__ENV.STUDENTS || 60);
const SEATS = Number(__ENV.SEATS || 120);
const SQL_LABEL = __ENV.SQL_LABEL || '?';
const LOGIN_WINDOW_SECONDS = Number(__ENV.LOGIN_WINDOW_SECONDS || 180);
const CONTESTED_COUNT = Number(__ENV.CONTESTED_COUNT || 10);
const CONTESTED_SEAT_INDEX = 1;
const REFRESH_MIN_SECONDS = Number(__ENV.REFRESH_MIN_SECONDS || 1);
const REFRESH_MAX_SECONDS = Number(__ENV.REFRESH_MAX_SECONDS || 3);
const POST_OPEN_MONITOR_SECONDS = Number(__ENV.POST_OPEN_MONITOR_SECONDS || 60);
// setup에서 로그인할 관측용 계정. 학생(1~STUDENTS번)과 겹치지 않게 시드 계정의 마지막 번호를 쓴다.
const MONITOR_USER_INDEX = 300;

// 좌석 경쟁에서 진 400은 정상 결과다. 커넥션 풀 타임아웃도 400이라 *_infra_error 카운터로 따로 판정한다.
http.setResponseCallback(http.expectedStatuses({ min: 200, max: 399 }, 400));

// --- 정확성 ---
const contestedFirstSuccess = new Counter('contested_first_success');
const contestedFirstConflict = new Counter('contested_first_conflict');
const unexpectedSeatConflict = new Counter('unexpected_seat_conflict');
const confirmMismatch = new Counter('confirm_mismatch');
const loginFailed = new Counter('login_failed');
const homeInfraError = new Counter('home_infra_error');
const seatReadInfraError = new Counter('seat_read_infra_error');
const openNotReady = new Counter('open_not_ready');
const soldOut = new Counter('student_sold_out');
const retryExhausted = new Counter('student_retry_exhausted');

// --- 사용자 체감 ---
// 오픈 순간 홈 새로고침을 누른 시점부터 예약 성공까지 / 내 좌석 확인까지
const timeToSeat = new Trend('time_to_seat_ms', true);
const timeToConfirm = new Trend('time_to_confirm_ms', true);
// 학생들이 오픈 시각에 얼마나 정확히 동시에 요청을 보냈는지 (k6 쪽 동기화 품질 확인용)
const openFireDelay = new Trend('open_fire_delay_ms', true);

// --- 커넥션 풀 (오픈 전 새로고침 구간 / 오픈 이후 구간을 나눠서 본다) ---
const hikariActivePre = new Trend('hikari_active_preopen');
const hikariPendingPre = new Trend('hikari_pending_preopen');
const hikariActiveOpen = new Trend('hikari_active_open');
const hikariPendingOpen = new Trend('hikari_pending_open');
const hikariAcquireMaxPre = new Trend('hikari_acquire_max_ms_preopen', true);
const hikariAcquireMaxOpen = new Trend('hikari_acquire_max_ms_open', true);
const hikariTimeouts = new Counter('hikari_timeouts_during_test');

const ALWAYS = ['max>=0']; // 리포트에 구간별 값을 남기기 위한 항상 통과하는 threshold

export const options = {
    summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
    setupTimeout: '1m',
    scenarios: {
        students: {
            executor: 'per-vu-iterations',
            exec: 'student',
            vus: STUDENTS,
            iterations: 1,
            maxDuration: `${LOGIN_WINDOW_SECONDS + 300}s`,
        },
        monitor: {
            executor: 'per-vu-iterations',
            exec: 'monitor',
            vus: 1,
            iterations: 1,
            maxDuration: `${LOGIN_WINDOW_SECONDS + POST_OPEN_MONITOR_SECONDS + 120}s`,
        },
    },
    thresholds: {
        // 정확성 (Q8)
        contested_first_success: ['count==1'],
        contested_first_conflict: [`count==${CONTESTED_COUNT - 1}`],
        unexpected_seat_conflict: ['count<1'],
        confirm_mismatch: ['count<1'],
        login_failed: ['count<1'],
        home_infra_error: ['count<1'],
        seat_read_infra_error: ['count<1'],
        reserve_infra_error: ['count<1'],
        // 성능 (Q8)
        'http_req_duration{type:login}': ['p(95)<1000'],
        'http_req_duration{type:reserve}': ['p(95)<1000'],
        time_to_seat_ms: ['p(95)<3000'],
        // 아래는 판정용이 아니라 리포트에 구간별 수치를 남기기 위한 것
        'http_req_duration{type:home-list,phase:preopen}': ALWAYS,
        'http_req_duration{type:home-myrv,phase:preopen}': ALWAYS,
        'http_req_duration{type:home-list,phase:open}': ALWAYS,
        'http_req_duration{type:home-myrv,phase:open}': ALWAYS,
        'http_req_duration{type:home-list,phase:confirm}': ALWAYS,
        'http_req_duration{type:home-myrv,phase:confirm}': ALWAYS,
        'http_req_duration{type:seat-status}': ALWAYS,
    },
};

// LocalDateTime 응답("2026-11-20T03:01:40.153436" 또는 [2026,11,20,3,1,40,153436000])을 로컬 시각 ms로.
// 서버(JVM)와 k6가 같은 PC라 둘 다 같은 로컬 시간대(KST)를 쓴다.
function parseLocalDateTime(value) {
    if (Array.isArray(value)) {
        return new Date(value[0], value[1] - 1, value[2], value[3] || 0, value[4] || 0, value[5] || 0,
            Math.floor((value[6] || 0) / 1e6)).getTime();
    }
    const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2})(?:\.(\d+))?)?/.exec(String(value));
    if (!m) {
        throw new Error(`reservationOpenAt 형식을 해석할 수 없습니다: ${value}`);
    }
    const ms = m[7] ? Number(m[7].slice(0, 3).padEnd(3, '0')) : 0;
    return new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]), Number(m[4]), Number(m[5]), Number(m[6] || 0), ms).getTime();
}

function sleepUntil(timestampMs) {
    const waitMs = timestampMs - Date.now();
    if (waitMs > 0) {
        sleep(waitMs / 1000);
    }
}

function seatNumber(index) {
    return `LT-${String(index).padStart(3, '0')}`;
}

function seatIndex(number) {
    return Number(String(number).replace('LT-', ''));
}

// 경쟁 그룹이 아닌 학생은 LT-002부터 한 자리씩 배정
function assignedSeatIndex(studentIndex) {
    return studentIndex - CONTESTED_COUNT + 2;
}

// 재시도할 때는 배정 좌석 범위 밖의 빈 좌석에서 고른다
const RETRY_POOL_START = STUDENTS - CONTESTED_COUNT + 2;

function pickRetrySeat(seats) {
    const pool = (seats || []).filter((s) => s.status === 'AVAILABLE' && seatIndex(s.seatNumber) >= RETRY_POOL_START);
    return pool.length > 0 ? pool[Math.floor(Math.random() * pool.length)].seatNumber : null;
}

export function setup() {
    if (STUDENTS > 299) {
        throw new Error('STUDENTS는 299 이하여야 합니다 (시드 계정 300개 중 1개는 관측용).');
    }
    if (SEATS < STUDENTS + 1) {
        throw new Error(`좌석(${SEATS})이 학생 수(${STUDENTS})보다 많아야 재시도 좌석이 남습니다.`);
    }

    const token = login(MONITOR_USER_INDEX);
    if (!token) {
        throw new Error('관측용 계정 로그인 실패. 시드 데이터와 앱 기동 상태를 확인하세요.');
    }

    const home = reloadHome(token, 'setup');
    if (!home.lecture) {
        throw new Error("'LT-ROOM' 강의를 찾지 못했습니다. .\\k6\\seed\\run-sql.ps1 seed.sql 을 먼저 실행하세요.");
    }

    const openAtMs = parseLocalDateTime(home.lecture.reservationOpenAt);
    const secondsToOpen = (openAtMs - Date.now()) / 1000;
    if (secondsToOpen < LOGIN_WINDOW_SECONDS || secondsToOpen > LOGIN_WINDOW_SECONDS + 600) {
        throw new Error(`오픈까지 ${secondsToOpen.toFixed(0)}초 남았습니다. 로그인 구간(${LOGIN_WINDOW_SECONDS}초)보다 길게 ` +
            `시드의 OpenDelaySec을 잡으세요 (run-open-day.ps1이 자동으로 맞춥니다).`);
    }

    // 결과가 0이어도 리포트와 threshold에 값이 남도록 샘플 0을 하나씩 넣어둔다
    [contestedFirstSuccess, contestedFirstConflict, unexpectedSeatConflict, confirmMismatch, loginFailed,
        homeInfraError, seatReadInfraError, openNotReady, soldOut, retryExhausted].forEach((c) => c.add(0));

    const poolMax = getActuatorMetric(token, 'hikaricp.connections.max');
    const timeout = getActuatorMetric(token, 'hikaricp.connections.timeout');

    return {
        token,
        lectureId: home.lecture.lectureId,
        openAtMs,
        poolMax: poolMax ? poolMax.VALUE : null,
        timeoutCountBefore: timeout ? timeout.COUNT : null,
    };
}

export function student(data) {
    const studentIndex = exec.scenario.iterationInTest; // 0 ~ STUDENTS-1, 학생마다 겹치지 않음
    const openAt = data.openAtMs;

    // 1) 오픈 3분 전 ~ 3초 전 사이 아무 때나 로그인
    const loginWindowMs = LOGIN_WINDOW_SECONDS * 1000;
    sleepUntil(openAt - loginWindowMs + Math.random() * (loginWindowMs - 3000));

    const token = login(studentIndex + 1);
    if (!token) {
        loginFailed.add(1);
        return;
    }

    // 2) 홈 진입 후 오픈 전까지 1~3초마다 새로고침
    if (!reloadHome(token, 'preopen').ok) homeInfraError.add(1);
    for (;;) {
        const next = Date.now() + (REFRESH_MIN_SECONDS + Math.random() * (REFRESH_MAX_SECONDS - REFRESH_MIN_SECONDS)) * 1000;
        if (next >= openAt) break;
        sleepUntil(next);
        if (!reloadHome(token, 'preopen').ok) homeInfraError.add(1);
    }

    // 3) 오픈 시각에 모두 동시에 홈 새로고침
    sleepUntil(openAt);
    const openStart = Date.now();
    openFireDelay.add(openStart - openAt);

    let home = reloadHome(token, 'open');
    for (let i = 0; home.ok && (!home.lecture || home.lecture.reservationStatus !== 'OPEN') && i < 10; i++) {
        // 아직 NOT_OPEN_YET으로 보이면 학생은 바로 다시 새로고침한다
        openNotReady.add(1);
        sleep(0.3);
        home = reloadHome(token, 'open');
    }
    if (!home.ok) {
        homeInfraError.add(1);
        return;
    }

    // 4) 예약 화면 진입 -> 좌석 선택 -> 예약
    let seats = parseSeats(getLectureById(token, data.lectureId, { type: 'seat-status' }));
    if (!seats) {
        seatReadInfraError.add(1);
        return;
    }

    const contested = studentIndex < CONTESTED_COUNT;
    let target = seatNumber(contested ? CONTESTED_SEAT_INDEX : assignedSeatIndex(studentIndex));

    for (let attempt = 1; attempt <= MAX_RESERVE_RETRY; attempt++) {
        const { outcome } = createReservation(token, data.lectureId, target);

        if (attempt === 1 && contested) {
            if (outcome === 'success') contestedFirstSuccess.add(1);
            if (outcome === 'conflict') contestedFirstConflict.add(1);
        }
        if (attempt === 1 && !contested && outcome === 'conflict') {
            unexpectedSeatConflict.add(1);
        }

        if (outcome === 'success') {
            timeToSeat.add(Date.now() - openStart);

            // 6) 성공 모달 -> 홈으로 이동해서 내 좌석 확인
            const confirm = reloadHome(token, 'confirm');
            if (!confirm.ok) {
                homeInfraError.add(1);
                return;
            }
            const mine = confirm.myReservations.find((r) => r.lectureId === data.lectureId);
            if (!mine || mine.mySeatNumber !== target) {
                confirmMismatch.add(1);
            }
            timeToConfirm.add(Date.now() - openStart);
            return;
        }
        if (outcome !== 'conflict') {
            return; // 인프라 실패 등은 client.js에서 집계/로그
        }

        // 5) 프론트는 실패 모달 확인 후 페이지 전체 새로고침 -> 좌석 화면 다시 조회
        seats = parseSeats(getLectureById(token, data.lectureId, { type: 'seat-status' }));
        if (!seats) {
            seatReadInfraError.add(1);
            return;
        }
        target = pickRetrySeat(seats);
        if (!target) {
            soldOut.add(1);
            return;
        }
    }
    retryExhausted.add(1);
}

export function monitor(data) {
    let warned = false;
    while (Date.now() < data.openAtMs + POST_OPEN_MONITOR_SECONDS * 1000) {
        const preOpen = Date.now() < data.openAtMs;
        const active = getActuatorMetric(data.token, 'hikaricp.connections.active');
        const pending = getActuatorMetric(data.token, 'hikaricp.connections.pending');
        const acquire = getActuatorMetric(data.token, 'hikaricp.connections.acquire');

        if (!active && !warned) {
            warned = true;
            console.warn('hikaricp 지표를 읽지 못했습니다. local 프로필로 앱을 띄웠는지 확인하세요.');
        }
        if (active) (preOpen ? hikariActivePre : hikariActiveOpen).add(active.VALUE);
        if (pending) (preOpen ? hikariPendingPre : hikariPendingOpen).add(pending.VALUE);
        // Micrometer Timer의 MAX는 초 단위이고 최근 구간의 최댓값이 잠시 유지된다
        if (acquire && acquire.MAX !== undefined) (preOpen ? hikariAcquireMaxPre : hikariAcquireMaxOpen).add(acquire.MAX * 1000);

        // 오픈 직전·직후 2초는 촘촘하게(0.25초) 본다
        const nearOpen = Math.abs(Date.now() - data.openAtMs) < 2000;
        sleep(nearOpen ? 0.25 : 1);
    }
}

export function teardown(data) {
    const timeout = getActuatorMetric(data.token, 'hikaricp.connections.timeout');
    if (timeout && data.timeoutCountBefore !== null) {
        hikariTimeouts.add(timeout.COUNT - data.timeoutCountBefore);
    }
}

// --- 결과 리포트: 기본 요약 + 시나리오 판정표 ---

function fmt(data, metricName, key) {
    const metric = data.metrics[metricName];
    if (!metric || !metric.values || metric.values[key] === undefined) {
        return '-';
    }
    const value = metric.values[key];
    return Number.isInteger(value) ? String(value) : value.toFixed(1);
}

function count(data, metricName) {
    const value = fmt(data, metricName, 'count');
    return value === '-' ? '0' : value;
}

function d(data, name) {
    return `${fmt(data, name, 'p(95)')} / ${fmt(data, name, 'max')}`;
}

function scenarioSection(data) {
    const poolMax = data.setup_data && data.setup_data.poolMax !== null ? data.setup_data.poolMax : '?';
    const infra = Number(count(data, 'reserve_infra_error')) + Number(count(data, 'home_infra_error'))
        + Number(count(data, 'seat_read_infra_error')) + Number(count(data, 'login_failed'));

    return [
        '',
        `## 예약 오픈 날 시나리오 (학생 ${STUDENTS}명 / 좌석 ${SEATS}석 / SQL 출력 ${SQL_LABEL} / 풀 ${poolMax})`,
        '',
        '### 정확성 (k6 기준, DB 검증은 run-open-day.ps1이 별도로 기록)',
        '',
        '| 항목 | 기대 | 결과 |',
        '| --- | ---: | ---: |',
        `| 같은 좌석 10명 첫 시도 성공 | 1 | ${count(data, 'contested_first_success')} |`,
        `| 같은 좌석 10명 첫 시도 실패("이미 예약된 좌석") | ${CONTESTED_COUNT - 1} | ${count(data, 'contested_first_conflict')} |`,
        `| 예약 성공 (전체) | ${STUDENTS} | ${count(data, 'reserve_success')} |`,
        `| 배정 좌석 충돌 (있으면 안 됨) | 0 | ${count(data, 'unexpected_seat_conflict')} |`,
        `| 내 좌석 확인 불일치 | 0 | ${count(data, 'confirm_mismatch')} |`,
        `| 인프라 오류 (로그인·홈·좌석조회·예약) | 0 | ${infra} |`,
        `| 오픈 순간 아직 NOT_OPEN_YET으로 보인 횟수 | - | ${count(data, 'open_not_ready')} |`,
        '',
        '### 성능 (p95 / max, ms)',
        '',
        '| 구간 | 값 | 목표 |',
        '| --- | ---: | --- |',
        `| 로그인 | ${d(data, 'http_req_duration{type:login}')} | p95 < 1000 |`,
        `| 오픈 전 새로고침 - 강의 목록 | ${d(data, 'http_req_duration{type:home-list,phase:preopen}')} | |`,
        `| 오픈 전 새로고침 - 내 예약 | ${d(data, 'http_req_duration{type:home-myrv,phase:preopen}')} | |`,
        `| 오픈 순간 새로고침 - 강의 목록 | ${d(data, 'http_req_duration{type:home-list,phase:open}')} | |`,
        `| 오픈 순간 새로고침 - 내 예약 | ${d(data, 'http_req_duration{type:home-myrv,phase:open}')} | |`,
        `| 예약 화면 좌석 조회 | ${d(data, 'http_req_duration{type:seat-status}')} | |`,
        `| 예약 API | ${d(data, 'http_req_duration{type:reserve}')} | p95 < 1000 |`,
        `| 오픈 → 좌석 확정 | ${d(data, 'time_to_seat_ms')} | p95 < 3000 |`,
        `| 오픈 → 내 좌석 확인까지 | ${d(data, 'time_to_confirm_ms')} | |`,
        `| 오픈 시각 대비 발사 지연 (동기화 품질) | ${d(data, 'open_fire_delay_ms')} | 수 ms 이내 |`,
        '',
        '### 커넥션 풀 (오픈 전 / 오픈 이후)',
        '',
        '| 지표 | 오픈 전 | 오픈 이후 |',
        '| --- | ---: | ---: |',
        `| 사용 중(active) 최대 / 풀 ${poolMax} | ${fmt(data, 'hikari_active_preopen', 'max')} | ${fmt(data, 'hikari_active_open', 'max')} |`,
        `| 대기(pending) 최대 | ${fmt(data, 'hikari_pending_preopen', 'max')} | ${fmt(data, 'hikari_pending_open', 'max')} |`,
        `| 커넥션 획득 대기 최대 (ms) | ${fmt(data, 'hikari_acquire_max_ms_preopen', 'max')} | ${fmt(data, 'hikari_acquire_max_ms_open', 'max')} |`,
        `| 획득 타임아웃 건수 (전체) | ${count(data, 'hikari_timeouts_during_test')} | |`,
        '',
    ].join('\n');
}

const baseSummary = createSummaryHandler('06-open-day-scenario');

export function handleSummary(data) {
    const output = baseSummary(data);
    const extra = scenarioSection(data);
    for (const key of Object.keys(output)) {
        if (key === 'stdout' || key.endsWith('-summary.md')) {
            output[key] += extra;
        }
    }
    return output;
}
