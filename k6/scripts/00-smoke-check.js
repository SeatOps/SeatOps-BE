// scripts/00-smoke-check.js
// ------------------------------------------------------------
// 목적:
// - 본격적인 부하테스트 전에 "테스트 가능한 상태인지" 확인합니다.
//   (시드 데이터 존재, 로그인, 좌석 조회, 예약/취소 쓰기 경로, Actuator 지표 노출)
// - 성능 한계를 찾는 테스트가 아닙니다.
//
// 전제: 강의가 "지금 열려 있는" 상태여야 합니다.
//   .\k6\seed\run-sql.ps1 reset-open.sql -OpenDelaySec 0
//
// 실행:
//   k6 run .\k6\scripts\00-smoke-check.js
// ------------------------------------------------------------

import { check, sleep } from 'k6';
import {
    cancelMyReservation,
    createReservation,
    getActuatorMetric,
    getLectureById,
    getLecturesList,
    login,
    parseSeats,
    resolveLectureId,
} from '../lib/client.js';
import { pickSeatNumber } from '../lib/config.js';
import { createSummaryHandler } from '../lib/summary.js';

export const options = {
    // smoke test는 API가 정상 동작하는지만 보므로 1명, 3회로 고정합니다.
    vus: 1,
    iterations: 3,

    summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],

    thresholds: {
        // smoke에서 실패가 하나라도 있으면 부하테스트 전에 환경부터 확인해야 합니다.
        http_req_failed: ['rate<0.01'],
        checks: ['rate>0.99'],

        // 엄격한 성능 목표가 아니라 "명백히 비정상적으로 느리지 않은가" 확인용입니다.
        http_req_duration: ['p(95)<1000'],
    },
};

export function setup() {
    const token = login(1);
    if (!token) {
        throw new Error('lt_user_001 로그인 실패. 시드 데이터(.\\k6\\seed\\run-sql.ps1 seed.sql)와 앱 기동 상태를 확인하세요.');
    }
    return { token, lectureId: resolveLectureId(token) };
}

export default function (data) {
    // 1. 목록 조회로 API 서버와 DB 연결을 확인합니다.
    getLecturesList(data.token);

    // 2. 좌석 현황(핵심 조회 API)을 확인합니다. 오픈 전이면 여기서 실패합니다.
    const seats = parseSeats(getLectureById(data.token, data.lectureId));
    check(seats, { 'smoke: seats loaded': (s) => Array.isArray(s) && s.length > 0 });

    // 3. 예약 -> 취소로 쓰기 경로를 확인하고, 데이터는 원래대로 돌려놓습니다.
    const seatNumber = pickSeatNumber(seats);
    const { outcome, reservationId } = createReservation(data.token, data.lectureId, seatNumber);
    check(outcome, { 'smoke: reserve succeeded': (o) => o === 'success' });
    if (reservationId) {
        cancelMyReservation(data.token, reservationId);
    }

    // 4. 05 시나리오의 모니터가 쓸 HikariCP 지표가 노출되는지 확인합니다.
    const poolMax = getActuatorMetric(data.token, 'hikaricp.connections.max');
    check(poolMax, { 'smoke: hikaricp metrics exposed': (m) => m !== null });

    sleep(1);
}

export const handleSummary = createSummaryHandler('00-smoke-check');
