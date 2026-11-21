// lib/client.js
// ------------------------------------------------------------
// SeatOps API 호출을 함수로 감싼 파일입니다.
//
// 설계 의도:
// - 시나리오 파일(scripts/*.js)은 "학생이 하는 행동"에 집중한다.
// - HTTP 세부 구현(토큰 헤더, 응답 해석)은 여기로 모은다.
// - tags를 일관되게 붙여 k6 결과에서 API별 지표를 분리한다.
//   (threshold에서 http_req_duration{type:reserve} 처럼 사용)
//
// 실제 엔드포인트 (컨트롤러 스캔 결과):
// - POST /login                          JSON {username, password} -> {accessToken, refreshToken}
// - GET  /api/lectures/list              예약 등록 반 목록
// - GET  /api/lectures/{lecture_id}      좌석 현황 (오픈 전이면 400 + code NOT_OPEN_YET)
// - POST /api/reservations               JSON {lectureId, seatNumber} -> 201 {reservationId, message}
// - DELETE /api/reservations/myRV/{id}   내 예약 취소
// - GET  /actuator/metrics/{name}        HikariCP 지표 (local 프로필에서만 노출, 로그인 필요)
//
// 중요 — 400이라고 다 비즈니스 실패가 아니다:
// CustomControllerAdvice가 RuntimeException을 전부 400으로 내린다.
// 그래서 HikariCP 커넥션 대기 타임아웃(CannotCreateTransactionException)이나 락 대기 타임아웃도
// 500이 아니라 400으로 나온다. 상태코드만 보면 "이미 예약된 좌석"과 구분이 안 되므로,
// 예약 응답은 메시지/코드로 분류하고(classifyReserveResponse) 알 수 없는 400은 인프라 실패로 센다.
// ------------------------------------------------------------

import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import { BASE_URL, LT_CLASSROOM_NAME, LT_PASSWORD, LECTURE_ID, ltUsername } from './config.js';

const JSON_HEADERS = { 'Content-Type': 'application/json' };

// 예약 결과별 카운터. 상태코드만으로는 구분이 안 되는 결과를 따로 센다.
export const reserveSuccess = new Counter('reserve_success');
export const reserveConflict = new Counter('reserve_conflict');
export const reserveNotOpen = new Counter('reserve_not_open');
export const reserveInfraError = new Counter('reserve_infra_error');

// 인프라 실패는 원인 메시지를 봐야 하므로 VU당 처음 몇 건만 콘솔에 남긴다 (로그 폭주 방지).
const MAX_INFRA_LOGS_PER_VU = 3;
let infraLogged = 0;

function authParams(token, tags) {
    return {
        headers: Object.assign({}, JSON_HEADERS, { Authorization: `Bearer ${token}` }),
        tags,
    };
}

export function safeJson(res) {
    try {
        return res.json();
    } catch (e) {
        return null;
    }
}

// --- 인증 ---

// index는 1부터: login(1) -> lt_user_001. 실패하면 null.
export function login(index) {
    const res = http.post(
        `${BASE_URL}/login`,
        JSON.stringify({ username: ltUsername(index), password: LT_PASSWORD }),
        { headers: JSON_HEADERS, tags: { type: 'login', api: 'POST /login' } },
    );

    const body = safeJson(res);
    check(res, {
        'login: status is 200': (r) => r.status === 200,
        'login: has accessToken': () => !!(body && body.accessToken),
    });

    return res.status === 200 && body ? body.accessToken : null;
}

// setup()에서 여러 계정을 한 번에 로그인한다. BCrypt 검증이 CPU를 쓰므로 묶음 단위로 보낸다.
// 반환값 tokens[i]는 lt_user_(startIndex + i)의 토큰이다.
export function loginUsers(count, startIndex = 1, chunkSize = 20) {
    const tokens = [];

    for (let offset = 0; offset < count; offset += chunkSize) {
        const requests = [];
        for (let i = offset; i < Math.min(offset + chunkSize, count); i++) {
            requests.push([
                'POST',
                `${BASE_URL}/login`,
                JSON.stringify({ username: ltUsername(startIndex + i), password: LT_PASSWORD }),
                { headers: JSON_HEADERS, tags: { type: 'login', api: 'POST /login' } },
            ]);
        }

        for (const res of http.batch(requests)) {
            const body = safeJson(res);
            if (res.status !== 200 || !body || !body.accessToken) {
                throw new Error(
                    `테스트 계정 로그인 실패 (status ${res.status}). ` +
                    '시드 데이터를 넣었는지(.\\k6\\seed\\run-sql.ps1 seed.sql), 앱이 떠 있는지 확인하세요.',
                );
            }
            tokens.push(body.accessToken);
        }
    }

    return tokens;
}

// --- 강의 / 좌석 현황 ---

export function getLecturesList(token) {
    const res = http.get(`${BASE_URL}/api/lectures/list`, authParams(token, {
        type: 'lecture-list',
        api: 'GET /api/lectures/list',
    }));

    check(res, {
        'lecture-list: status is 200': (r) => r.status === 200,
        'lecture-list: response is array': (r) => Array.isArray(safeJson(r)),
    });

    return res;
}

// 홈 화면 진입/새로고침. 실제 프론트(Home.jsx)는 강의 목록과 내 예약을 서로 기다리지 않고 동시에 부르므로
// batch로 같이 보낸다. 오픈 여부도 프론트처럼 목록 응답의 reservationStatus로 판단한다.
// phase 태그로 오픈 전 새로고침 / 오픈 순간 / 예약 후 확인 구간의 지표를 나눈다.
export function reloadHome(token, phase) {
    const [listRes, myRes] = http.batch([
        ['GET', `${BASE_URL}/api/lectures/list`, null,
            authParams(token, { type: 'home-list', phase, api: 'GET /api/lectures/list' })],
        ['GET', `${BASE_URL}/api/reservations/myRV`, null,
            authParams(token, { type: 'home-myrv', phase, api: 'GET /api/reservations/myRV' })],
    ]);

    check(listRes, { 'home-list: status is 200': (r) => r.status === 200 });
    check(myRes, { 'home-myrv: status is 200': (r) => r.status === 200 });

    const lectures = safeJson(listRes);
    const myReservations = safeJson(myRes);

    return {
        ok: listRes.status === 200 && myRes.status === 200,
        lecture: Array.isArray(lectures) ? lectures.find((l) => l.classroomName === LT_CLASSROOM_NAME) : null,
        myReservations: Array.isArray(myReservations) ? myReservations : [],
    };
}

// LECTURE_ID 환경 변수가 없으면 목록에서 LT-ROOM 강의를 찾는다.
export function resolveLectureId(token) {
    if (LECTURE_ID) {
        return LECTURE_ID;
    }

    const lectures = safeJson(getLecturesList(token)) || [];
    const lecture = Array.isArray(lectures)
        ? lectures.find((item) => item.classroomName === LT_CLASSROOM_NAME)
        : null;

    if (!lecture) {
        throw new Error(`'${LT_CLASSROOM_NAME}' 강의를 찾지 못했습니다. 시드 데이터를 먼저 넣으세요.`);
    }
    return lecture.lectureId;
}

export function isNotOpenYet(res) {
    const body = res.status === 400 ? safeJson(res) : null;
    return !!(body && body.code === 'NOT_OPEN_YET');
}

// 좌석 현황 조회.
// - type: 'seat-status' (오픈 후 조회) / 'seat-poll' (오픈을 기다리며 새로고침하는 구간)
//   두 구간은 응답 성격이 달라서(오픈 전 400은 매우 빠름) 지표를 섞지 않는다.
// - allowNotOpen: 오픈 전 400 NOT_OPEN_YET을 정상 결과로 볼지 여부
export function getLectureById(token, lectureId, { type = 'seat-status', allowNotOpen = false } = {}) {
    const res = http.get(`${BASE_URL}/api/lectures/${lectureId}`, authParams(token, {
        type,
        api: 'GET /api/lectures/{lecture_id}',
    }));

    if (allowNotOpen) {
        check(res, {
            [`${type}: status is 200 or NOT_OPEN_YET`]: (r) => r.status === 200 || isNotOpenYet(r),
        });
    } else {
        check(res, {
            [`${type}: status is 200`]: (r) => r.status === 200,
        });
    }

    return res;
}

export function parseSeats(res) {
    if (res.status !== 200) {
        return null;
    }
    const body = safeJson(res);
    return body && Array.isArray(body.seats) ? body.seats : null;
}

// --- 예약 ---

// 예약 응답을 결과 유형으로 분류한다. 메시지는 ReservationService / CustomControllerAdvice 기준.
export function classifyReserveResponse(res) {
    if (res.status === 201) {
        return 'success';
    }

    if (res.status === 400) {
        const body = safeJson(res) || {};
        const message = body.message || '';

        if (body.code === 'NOT_OPEN_YET') return 'not_open';
        if (body.code === 'CLOSED') return 'closed';
        // "이미 예약된 좌석입니다." / "이미 다른 사용자가 해당 좌석을 예약했습니다." / "이미 이 강의에 예약된 내역이 있습니다."
        if (message.indexOf('이미') !== -1) return 'conflict';
        if (message.indexOf('좌석이 존재하지') !== -1 || message.indexOf('막힌 좌석') !== -1) return 'invalid_seat';
    }

    // 커넥션 풀 타임아웃, 락 대기 타임아웃, 5xx, k6 요청 타임아웃(status 0) 등
    return 'infra';
}

export function createReservation(token, lectureId, seatNumber) {
    const res = http.post(
        `${BASE_URL}/api/reservations`,
        JSON.stringify({ lectureId, seatNumber }),
        authParams(token, { type: 'reserve', api: 'POST /api/reservations' }),
    );

    const outcome = classifyReserveResponse(res);

    if (outcome === 'success') reserveSuccess.add(1);
    else if (outcome === 'conflict') reserveConflict.add(1);
    else if (outcome === 'not_open') reserveNotOpen.add(1);
    else if (outcome === 'infra') {
        reserveInfraError.add(1);
        if (infraLogged < MAX_INFRA_LOGS_PER_VU) {
            infraLogged++;
            console.warn(`[reserve infra error] status=${res.status} duration=${res.timings.duration}ms body=${String(res.body).slice(0, 200)}`);
        }
    }

    check(res, {
        // 좌석 경쟁에서 진 것(conflict)은 정상적인 비즈니스 결과다. 인프라 실패만 실패로 본다.
        'reserve: no infra error': () => outcome !== 'infra',
    });

    const body = outcome === 'success' ? safeJson(res) : null;
    return { res, outcome, reservationId: body ? body.reservationId : null };
}

// 에러 시나리오용: 토큰 없이 예약 시도
export function createReservationWithoutToken(lectureId, seatNumber) {
    return http.post(
        `${BASE_URL}/api/reservations`,
        JSON.stringify({ lectureId, seatNumber }),
        { headers: JSON_HEADERS, tags: { type: 'reserve-unauthorized', api: 'POST /api/reservations (no token)' } },
    );
}

export function cancelMyReservation(token, reservationId) {
    const res = http.del(`${BASE_URL}/api/reservations/myRV/${reservationId}`, null, authParams(token, {
        type: 'cancel',
        api: 'DELETE /api/reservations/myRV/{reservation_id}',
    }));

    check(res, {
        'cancel: status is 200': (r) => r.status === 200,
    });

    return res;
}

// --- 관측 (Actuator) ---

// /actuator/metrics/{name} 응답의 measurements를 { VALUE: n, COUNT: n, MAX: n ... } 형태로 돌려준다.
// 지표가 없거나(404) 노출이 안 되어 있으면 null.
export function getActuatorMetric(token, name) {
    const res = http.get(`${BASE_URL}/actuator/metrics/${name}`, authParams(token, {
        type: 'monitor',
        api: 'GET /actuator/metrics/{name}',
    }));

    if (res.status !== 200) {
        return null;
    }

    const body = safeJson(res);
    if (!body || !Array.isArray(body.measurements)) {
        return null;
    }

    const values = {};
    for (const m of body.measurements) {
        values[m.statistic] = m.value;
    }
    return values;
}
