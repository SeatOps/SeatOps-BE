// scripts/04-error-scenario.js
// ------------------------------------------------------------
// 목적:
// - 실패를 의도적으로 만들어, 서버 로그에서 어떤 실패가 어떻게 찍히는지 관찰합니다.
//
// 만드는 실패 (코드로 추적한 실제 동작):
// - 없는 좌석 예약        -> ReservationService가 IllegalArgumentException
//                           -> CustomControllerAdvice.handleIllegalArgumentException -> 400, WARN 로그
// - 이미 잡힌 좌석 예약   -> IllegalStateException("이미 예약된 좌석입니다.")
//                           -> handleRuntimeException -> 400, ERROR 로그 + 스택트레이스
// - 토큰 없이 예약        -> /api/reservations 는 USER 권한 필요 -> authenticationEntryPoint -> 401
//
// 관찰 포인트:
// - "이미 예약된 좌석"은 정상적인 좌석 경쟁 결과인데 ERROR 레벨 + 스택트레이스로 남습니다.
//   오픈 순간 수십 건이 동시에 나오면 로그 출력 자체가 비용이 되고, 진짜 장애 로그를 묻어버립니다.
//
// 전제: 강의가 열려 있어야 합니다 (.\k6\seed\run-sql.ps1 reset-open.sql -OpenDelaySec 0)
//
// 실행:
//   k6 run .\k6\scripts\04-error-scenario.js
// ------------------------------------------------------------

import http from 'k6/http';
import { check, sleep } from 'k6';
import {
    cancelMyReservation,
    createReservation,
    createReservationWithoutToken,
    loginUsers,
    resolveLectureId,
    safeJson,
} from '../lib/client.js';
import { randomSleepSeconds } from '../lib/config.js';
import { createSummaryHandler } from '../lib/summary.js';

// 400/401은 의도한 결과이므로 HTTP 실패로 세지 않습니다.
http.setResponseCallback(http.expectedStatuses({ min: 200, max: 399 }, 400, 401));

const OCCUPIED_SEAT = 'LT-001';
const MISSING_SEAT = 'LT-999';
const ERROR_VUS = 5;

export const options = {
    summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],

    scenarios: {
        error_scenario: {
            // 로그를 안정적으로 계속 만들기 위한 단순한 실행 모델입니다.
            executor: 'constant-vus',
            vus: ERROR_VUS,
            duration: '1m',
        },
    },
    thresholds: {
        // 오류를 의도적으로 만들기 때문에 http_req_failed 기준은 두지 않고,
        // "의도한 실패가 의도한 방식으로 발생했는가"를 checks로 봅니다.
        checks: ['rate>0.95'],
    },
};

export function setup() {
    // 1번 계정이 OCCUPIED_SEAT을 먼저 잡아두고, 나머지 계정(2~6번)이 실패 요청을 보냅니다.
    const tokens = loginUsers(ERROR_VUS + 1);
    const lectureId = resolveLectureId(tokens[0]);
    const { reservationId } = createReservation(tokens[0], lectureId, OCCUPIED_SEAT);
    return { tokens, lectureId, occupierReservationId: reservationId };
}

export default function (data) {
    const token = data.tokens[1 + ((__VU - 1) % ERROR_VUS)];
    const traffic = Math.random();

    if (traffic < 0.5) {
        const { res } = createReservation(token, data.lectureId, MISSING_SEAT);
        check(res, {
            'error: missing seat -> 400': (r) => r.status === 400
                && String((safeJson(r) || {}).message).indexOf('좌석이 존재하지') !== -1,
        });
    } else if (traffic < 0.8) {
        const { outcome } = createReservation(token, data.lectureId, OCCUPIED_SEAT);
        check(outcome, { 'error: occupied seat -> conflict 400': (o) => o === 'conflict' });
    } else {
        const res = createReservationWithoutToken(data.lectureId, OCCUPIED_SEAT);
        check(res, { 'error: no token -> 401': (r) => r.status === 401 });
    }

    sleep(randomSleepSeconds());
}

export function teardown(data) {
    if (data.occupierReservationId) {
        cancelMyReservation(data.tokens[0], data.occupierReservationId);
    }
}

export const handleSummary = createSummaryHandler('04-error-scenario');
