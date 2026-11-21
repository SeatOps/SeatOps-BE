// scripts/05-reservation-open-rush.js
// ------------------------------------------------------------
// 목적:
// - 사용자 피드백 "예약이 열리는 시간에 로딩이 걸린다"를 그대로 재현합니다.
// - 학생 N명이 오픈 전부터 예약 페이지를 새로고침하며 기다리다가, 오픈 순간 일제히 좌석을 누르는 상황입니다.
//
// 학생 1명(VU 1개)의 행동:
//   1) 오픈 전 아무 때나 접속 (ARRIVAL_SPREAD_SECONDS 안에서 분산)
//   2) 오픈될 때까지 POLL_INTERVAL_SECONDS마다 좌석 현황 새로고침 (오픈 전엔 400 NOT_OPEN_YET)
//   3) 열리면 인기 좌석 위주로 골라서 예약
//   4) "이미 예약된 좌석"이면 현황 새로고침 후 다른 자리로 재시도 (최대 MAX_RESERVE_RETRY회)
//
// 검증하는 가설 (결과 리포트 하단 "가설별 관찰 지표" 표):
//   ① HikariCP 커넥션 풀 고갈   — monitor 시나리오가 1초마다 hikaricp.* 지표를 수집
//   ② 좌석 비관적 락 경합       — 예약 충돌 수, 예약 API 지연 + lock-stats.sql 전/후 비교
//   ③ 오픈 전 새로고침 폭주     — seat-poll 구간 응답 시간
//   ④ SQL 콘솔 출력 비용        — 같은 조건으로 .\gradlew bootRun --args='--spring.jpa.show-sql=false' 로 앱을 띄워 비교
//
// 주의: 오픈 전 새로고침을 GET /api/lectures/{id}로 하는데, 실제 프론트는 오픈 전에 이 API를 부르지 않는다
//       (홈의 강의 목록 + 내 예약을 다시 부름). 그래서 가설③은 06-open-day-scenario.js로 측정한다.
//
// 실행 (권장: 리셋/락지표 전후 측정까지 한 번에):
//   .\k6\run-open-rush.ps1 -RushVus 50
//
// 직접 실행:
//   .\k6\seed\run-sql.ps1 reset-open.sql -OpenDelaySec 60
//   $env:RUSH_VUS='50'; k6 run .\k6\scripts\05-reservation-open-rush.js
// ------------------------------------------------------------

import http from 'k6/http';
import { sleep } from 'k6';
import exec from 'k6/execution';
import { Counter, Trend } from 'k6/metrics';
import {
    createReservation,
    getActuatorMetric,
    getLectureById,
    isNotOpenYet,
    loginUsers,
    parseSeats,
    resolveLectureId,
} from '../lib/client.js';
import { MAX_RESERVE_RETRY, POLL_INTERVAL_SECONDS, pickSeatNumber } from '../lib/config.js';
import { createSummaryHandler } from '../lib/summary.js';

const RUSH_VUS = Number(__ENV.RUSH_VUS || 50);
const ARRIVAL_SPREAD_SECONDS = Number(__ENV.ARRIVAL_SPREAD_SECONDS || 20);
const MAX_WAIT_SECONDS = Number(__ENV.MAX_WAIT_SECONDS || 180);
// 모니터는 학생들과 상태를 공유할 수 없어 고정 시간 동안 돈다. 오픈 지연 + 몰림이 끝날 시간보다 길게 잡는다.
const MONITOR_DURATION = __ENV.MONITOR_DURATION || '2m30s';

// 좌석 경쟁에서 진 400, 오픈 전 400은 정상적인 결과다.
// 커넥션 풀 타임아웃도 400으로 나오기 때문에 http_req_failed 대신 *_infra_error 카운터로 판정한다.
http.setResponseCallback(http.expectedStatuses({ min: 200, max: 399 }, 400));

// --- 사용자 체감 지표 ---
// 오픈된 좌석 페이지를 요청한 순간부터 예약 성공까지. 학생이 말하는 "로딩"에 가장 가까운 값이다.
const timeToSeat = new Trend('time_to_seat_ms', true);
const reserveAttempts = new Trend('reserve_attempts_per_student');
const soldOut = new Counter('student_sold_out');
const retryExhausted = new Counter('student_retry_exhausted');
const gaveUpWaiting = new Counter('student_gave_up_waiting');
const seatReadInfraError = new Counter('seat_read_infra_error');

// --- 가설① 커넥션 풀 지표 ---
const hikariActive = new Trend('hikari_active');
const hikariPending = new Trend('hikari_pending');
const hikariAcquireMaxMs = new Trend('hikari_acquire_max_ms', true);
const hikariTimeouts = new Counter('hikari_timeouts_during_test');

let monitorWarned = false;

export const options = {
    summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],

    // 학생 수만큼 BCrypt 로그인을 하므로 setup이 길어질 수 있다.
    setupTimeout: '3m',

    scenarios: {
        rush: {
            // 학생 1명 = VU 1개 = iteration 1회. 각자 오픈을 기다렸다가 자리 하나를 잡고 끝난다.
            executor: 'per-vu-iterations',
            exec: 'student',
            vus: RUSH_VUS,
            iterations: 1,
            maxDuration: `${MAX_WAIT_SECONDS + 120}s`,
        },
        monitor: {
            // 부하와 별개로 1초마다 서버 내부 상태(HikariCP)를 기록한다.
            executor: 'constant-vus',
            exec: 'monitor',
            vus: 1,
            duration: MONITOR_DURATION,
        },
    },
    thresholds: {
        // 아래 기준은 "개선 목표"다. 개선 전 측정에서는 실패하는 것이 정상일 수 있다.
        reserve_infra_error: ['count<1'],
        seat_read_infra_error: ['count<1'],
        'http_req_duration{type:reserve}': ['p(95)<1000'],
        'http_req_duration{type:seat-poll}': ['p(95)<1000'],
        'http_req_duration{type:seat-status}': ['p(95)<1000'],
        time_to_seat_ms: ['p(95)<3000'],
    },
};

function readHikariTimeoutCount(token) {
    const metric = getActuatorMetric(token, 'hikaricp.connections.timeout');
    return metric && metric.COUNT !== undefined ? metric.COUNT : null;
}

export function setup() {
    const tokens = loginUsers(RUSH_VUS);
    const lectureId = resolveLectureId(tokens[0]);
    const poolMax = getActuatorMetric(tokens[0], 'hikaricp.connections.max');

    return {
        tokens,
        lectureId,
        poolMax: poolMax ? poolMax.VALUE : null,
        timeoutCountBefore: readHikariTimeoutCount(tokens[0]),
    };
}

export function student(data) {
    // per-vu-iterations + iterations 1 이라 iterationInTest가 학생마다 겹치지 않는 번호가 된다.
    const token = data.tokens[exec.scenario.iterationInTest % data.tokens.length];

    // 1) 학생마다 예약 페이지에 들어오는 시점이 다르다
    sleep(Math.random() * ARRIVAL_SPREAD_SECONDS);

    // 2) 오픈될 때까지 새로고침
    let seats = null;
    let openRequestedAt = 0;
    const waitStartedAt = Date.now();

    while (Date.now() - waitStartedAt < MAX_WAIT_SECONDS * 1000) {
        const requestedAt = Date.now();
        const res = getLectureById(token, data.lectureId, { type: 'seat-poll', allowNotOpen: true });

        if (res.status === 200) {
            seats = parseSeats(res);
            openRequestedAt = requestedAt;
            break;
        }
        if (!isNotOpenYet(res)) {
            seatReadInfraError.add(1);
        }
        sleep(POLL_INTERVAL_SECONDS * (0.8 + Math.random() * 0.4));
    }

    if (!seats) {
        gaveUpWaiting.add(1);
        return;
    }

    // 3) 자리를 고르고 예약, 4) 이미 누가 잡았으면 새로고침 후 다른 자리
    for (let attempt = 1; attempt <= MAX_RESERVE_RETRY; attempt++) {
        const seatNumber = pickSeatNumber(seats);
        if (!seatNumber) {
            soldOut.add(1);
            return;
        }

        const { outcome } = createReservation(token, data.lectureId, seatNumber);
        if (outcome === 'success') {
            timeToSeat.add(Date.now() - openRequestedAt);
            reserveAttempts.add(attempt);
            return;
        }
        if (outcome !== 'conflict') {
            // 인프라 실패 등은 client.js에서 이미 집계/로그했다. 학생은 여기서 포기한 것으로 본다.
            return;
        }

        seats = parseSeats(getLectureById(token, data.lectureId, { type: 'seat-status' }));
        if (!seats) {
            seatReadInfraError.add(1);
            return;
        }
    }

    retryExhausted.add(1);
}

export function monitor(data) {
    const token = data.tokens[0];
    const active = getActuatorMetric(token, 'hikaricp.connections.active');
    const pending = getActuatorMetric(token, 'hikaricp.connections.pending');
    const acquire = getActuatorMetric(token, 'hikaricp.connections.acquire');

    if (!active && !monitorWarned) {
        monitorWarned = true;
        console.warn('hikaricp 지표를 읽지 못했습니다. local 프로필로 앱을 띄웠는지, actuator 의존성이 반영됐는지 확인하세요.');
    }

    if (active) hikariActive.add(active.VALUE);
    if (pending) hikariPending.add(pending.VALUE);
    // Micrometer Timer의 MAX는 초 단위다
    if (acquire && acquire.MAX !== undefined) hikariAcquireMaxMs.add(acquire.MAX * 1000);

    sleep(1);
}

export function teardown(data) {
    const after = readHikariTimeoutCount(data.tokens[0]);
    if (after !== null && data.timeoutCountBefore !== null) {
        hikariTimeouts.add(after - data.timeoutCountBefore);
    }
}

// --- 결과 리포트: 기본 요약 + 가설별 관찰 지표 ---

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

function hypothesisSection(data) {
    const poolMax = data.setup_data && data.setup_data.poolMax !== null ? data.setup_data.poolMax : '?';
    const reserve = 'http_req_duration{type:reserve}';
    const poll = 'http_req_duration{type:seat-poll}';
    const status = 'http_req_duration{type:seat-status}';

    return [
        '',
        `## 가설별 관찰 지표 (학생 ${RUSH_VUS}명)`,
        '',
        '| 구분 | 지표 | 값 | 읽는 법 |',
        '| --- | --- | ---: | --- |',
        `| 사용자 체감 | 좌석 확정까지 p50 / p95 / max (ms) | ${fmt(data, 'time_to_seat_ms', 'med')} / ${fmt(data, 'time_to_seat_ms', 'p(95)')} / ${fmt(data, 'time_to_seat_ms', 'max')} | 오픈된 페이지 요청 ~ 예약 성공. 학생이 말하는 "로딩" |`,
        `| 사용자 체감 | 성공 / 만석 / 재시도 소진 / 대기 포기 | ${count(data, 'reserve_success')} / ${count(data, 'student_sold_out')} / ${count(data, 'student_retry_exhausted')} / ${count(data, 'student_gave_up_waiting')} | |`,
        `| ① 커넥션 풀 | 대기 중(pending) 최대 | ${fmt(data, 'hikari_pending', 'max')} | 0보다 크면 커넥션을 못 받고 줄 선 요청이 있었다 |`,
        `| ① 커넥션 풀 | 사용 중(active) 최대 / 풀 크기 | ${fmt(data, 'hikari_active', 'max')} / ${poolMax} | 풀 크기에 붙어 있으면 풀이 꽉 찼다 |`,
        `| ① 커넥션 풀 | 커넥션 획득 대기 최대 (ms) | ${fmt(data, 'hikari_acquire_max_ms', 'max')} | |`,
        `| ① 커넥션 풀 | 획득 타임아웃 건수 | ${count(data, 'hikari_timeouts_during_test')} | 30초 기다리다 실패한 요청. 사용자에겐 400으로 보인다 |`,
        `| ② 좌석 락 | 예약 충돌(이미 예약됨) 건수 | ${count(data, 'reserve_conflict')} | 같은 좌석을 동시에 누른 횟수 |`,
        `| ② 좌석 락 | 예약 API p95 / max (ms) | ${fmt(data, reserve, 'p(95)')} / ${fmt(data, reserve, 'max')} | 락 대기 시간 자체는 lock-stats 전/후 차이로 확인 |`,
        `| ③ 새로고침 | 오픈 대기 새로고침 p95 / max (ms) | ${fmt(data, poll, 'p(95)')} / ${fmt(data, poll, 'max')} | 오픈 순간 첫 좌석 조회가 여기 포함된다 |`,
        `| ③ 새로고침 | 오픈 후 좌석 재조회 p95 / max (ms) | ${fmt(data, status, 'p(95)')} / ${fmt(data, status, 'max')} | |`,
        `| 인프라 실패 | 예약 / 좌석 조회 | ${count(data, 'reserve_infra_error')} / ${count(data, 'seat_read_infra_error')} | 0이 아니면 콘솔의 [reserve infra error] 로그 확인 |`,
        '',
    ].join('\n');
}

const baseSummary = createSummaryHandler('05-reservation-open-rush');

export function handleSummary(data) {
    const output = baseSummary(data);
    const extra = hypothesisSection(data);

    for (const key of Object.keys(output)) {
        if (key === 'stdout' || key.endsWith('-summary.md')) {
            output[key] += extra;
        }
    }
    return output;
}
