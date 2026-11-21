// scripts/03-arrival-rate.js
// ------------------------------------------------------------
// 목적:
// - VU 수가 아니라 "초당 요청 시작 수" 기준으로 좌석 현황 조회 부하를 만듭니다.
// - "좌석 현황 조회를 초당 N건 처리할 수 있는가?"를 확인할 때 사용합니다.
//
// ramping-vus와 차이:
// - ramping-vus: 동시 사용자 수를 늘립니다 (서버가 느려지면 요청 수도 같이 줄어듦).
// - constant-arrival-rate: 서버가 느려져도 요청 시작률을 유지하려고 합니다 (오픈 순간처럼 몰리는 상황에 가까움).
//
// 전제: 강의가 열려 있어야 합니다 (.\k6\seed\run-sql.ps1 reset-open.sql -OpenDelaySec 0)
//
// 실행:
//   k6 run .\k6\scripts\03-arrival-rate.js
//
// 요청률 변경:
//   $env:TARGET_RATE='100'
//   k6 run .\k6\scripts\03-arrival-rate.js
// ------------------------------------------------------------

import { getLectureById, loginUsers, resolveLectureId } from '../lib/client.js';
import { createSummaryHandler } from '../lib/summary.js';

const TARGET_RATE = Number(__ENV.TARGET_RATE || 30);
const TOKEN_POOL_SIZE = 20;

export const options = {
    summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],

    scenarios: {
        fixed_rate: {
            executor: 'constant-arrival-rate',

            // 초당 TARGET_RATE개의 요청 시작을 목표로 합니다.
            rate: TARGET_RATE,
            timeUnit: '1s',
            duration: '2m',

            // 요청률 유지를 위해 미리 확보하는 VU 수 / 서버가 느려질 때 늘릴 수 있는 최대 VU 수.
            // maxVUs에 자주 닿는다면 서버가 느리거나 목표 rate가 너무 높은 것입니다.
            preAllocatedVUs: 20,
            maxVUs: 100,
        },
    },
    thresholds: {
        // 실패율이 오르면 목표 RPS를 감당하지 못한다는 신호입니다.
        http_req_failed: ['rate<0.01'],
        'http_req_duration{type:seat-status}': ['p(95)<500'],
    },
};

export function setup() {
    // 조회만 하므로 소수 계정 토큰을 돌려 씁니다.
    const tokens = loginUsers(TOKEN_POOL_SIZE);
    return { tokens, lectureId: resolveLectureId(tokens[0]) };
}

export default function (data) {
    // arrival-rate 모델에서는 iteration 시작 속도가 고정되므로 think time(sleep)을 넣지 않습니다.
    const token = data.tokens[(__VU - 1) % data.tokens.length];
    getLectureById(token, data.lectureId);
}

export const handleSummary = createSummaryHandler('03-arrival-rate');
