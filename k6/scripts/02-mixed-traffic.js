// scripts/02-mixed-traffic.js
// ------------------------------------------------------------
// 목적:
// - 예약 기간 중 평상시 트래픽을 단순화해 재현합니다.
// - 80%는 좌석 현황 조회, 20%는 쓰기(좌석 예약 -> 바로 취소)로 가정합니다.
//
// 왜 예약 후 바로 취소하는가:
// - 이 서비스는 1인 1강의 1좌석(uk_lecture_user)이라, 예약만 반복하면 금방 "이미 예약됨"만 남습니다.
// - 예약/취소를 짝으로 돌려야 쓰기 부하(비관적 락, insert/delete)를 일정하게 유지할 수 있습니다.
//   실제로도 학생들이 자리를 바꾸거나 취소하는 흐름이 있습니다.
//
// 전제: 강의가 열려 있어야 합니다 (.\k6\seed\run-sql.ps1 reset-open.sql -OpenDelaySec 0)
//
// 실행:
//   k6 run .\k6\scripts\02-mixed-traffic.js
// ------------------------------------------------------------

import http from 'k6/http';
import { sleep } from 'k6';
import {
    cancelMyReservation,
    createReservation,
    getLectureById,
    loginUsers,
    parseSeats,
    resolveLectureId,
} from '../lib/client.js';
import { pickSeatNumber, randomSleepSeconds } from '../lib/config.js';
import { createSummaryHandler } from '../lib/summary.js';

// "이미 예약된 좌석" 같은 비즈니스 400은 관찰 대상인 정상 결과로 본다.
// 단, 커넥션 풀 타임아웃도 400으로 나오므로 그건 reserve_infra_error 카운터로 따로 잡는다.
http.setResponseCallback(http.expectedStatuses({ min: 200, max: 399 }, 400));

const MAX_VUS = 50;

export const options = {
    summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],

    scenarios: {
        mixed_traffic: {
            // "조회와 쓰기가 동시에 늘 때 어떤 API가 먼저 느려지는가"를 관찰합니다.
            executor: 'ramping-vus',
            stages: [
                { duration: '30s', target: 10 },
                { duration: '1m', target: 30 },
                { duration: '1m', target: MAX_VUS },
                { duration: '30s', target: 0 },
            ],
            gracefulRampDown: '10s',
        },
    },
    thresholds: {
        http_req_failed: ['rate<0.05'],
        reserve_infra_error: ['count<1'],
        'http_req_duration{type:seat-status}': ['p(95)<700'],
        // 쓰기는 비관적 락 + insert가 있어 조회보다 느릴 수 있으므로 기준을 따로 둡니다.
        'http_req_duration{type:reserve}': ['p(95)<1200'],
    },
};

export function setup() {
    // 쓰기 VU끼리 같은 계정을 쓰면 "이미 이 강의에 예약된 내역"이 섞이므로 VU마다 다른 계정을 씁니다.
    const tokens = loginUsers(MAX_VUS);
    return { tokens, lectureId: resolveLectureId(tokens[0]) };
}

export default function (data) {
    const token = data.tokens[(__VU - 1) % data.tokens.length];

    if (Math.random() < 0.8) {
        // 80%: 좌석 현황 조회
        getLectureById(token, data.lectureId);
    } else {
        // 20%: 현황을 보고 빈 자리를 예약했다가 바로 취소
        const seats = parseSeats(getLectureById(token, data.lectureId));
        const seatNumber = pickSeatNumber(seats);
        if (seatNumber) {
            const { reservationId } = createReservation(token, data.lectureId, seatNumber);
            if (reservationId) {
                cancelMyReservation(token, reservationId);
            }
        }
    }

    sleep(randomSleepSeconds());
}

export const handleSummary = createSummaryHandler('02-mixed-traffic');
