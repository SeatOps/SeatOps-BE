// scripts/01-baseline.js
// ------------------------------------------------------------
// 목적:
// - 좌석 현황 조회(GET /api/lectures/{lecture_id})의 기준 성능을 측정합니다.
// - 예약 페이지에서 가장 많이 호출되는 API라서, 개선 전/후 비교의 기준선으로 씁니다.
//
// 관찰할 것:
// - k6: http_req_duration{type:seat-status} p95, http_req_failed
//
// 전제: 강의가 열려 있어야 합니다 (.\k6\seed\run-sql.ps1 reset-open.sql -OpenDelaySec 0)
//
// 실행:
//   k6 run .\k6\scripts\01-baseline.js
//
// 결과 이름 변경:
//   $env:RESULT_NAME='baseline-before-fix'
//   k6 run .\k6\scripts\01-baseline.js
// ------------------------------------------------------------

import { sleep } from 'k6';
import { getLectureById, loginUsers, resolveLectureId } from '../lib/client.js';
import { randomSleepSeconds } from '../lib/config.js';
import { createSummaryHandler } from '../lib/summary.js';

const MAX_VUS = 10;

export const options = {
    // p99는 tail latency 설명에 유용하지만, 짧은 로컬 테스트는 표본이 적어 흔들릴 수 있어 threshold는 p95 중심으로 둡니다.
    summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],

    scenarios: {
        baseline: {
            // 동시에 보고 있는 학생 수를 단계적으로 늘리면서 응답 시간 변화를 봅니다.
            executor: 'ramping-vus',
            stages: [
                { duration: '30s', target: 5 },
                { duration: '1m', target: MAX_VUS },
                { duration: '30s', target: 0 },
            ],
            gracefulRampDown: '10s',
        },
    },
    thresholds: {
        http_req_failed: ['rate<0.01'],
        'http_req_duration{type:seat-status}': ['p(95)<500'],
    },
};

export function setup() {
    // 조회만 하므로 VU 수만큼만 로그인해서 토큰을 나눠 씁니다.
    const tokens = loginUsers(MAX_VUS);
    return { tokens, lectureId: resolveLectureId(tokens[0]) };
}

export default function (data) {
    const token = data.tokens[(__VU - 1) % data.tokens.length];
    getLectureById(token, data.lectureId);

    // 실제 학생은 같은 화면을 쉬지 않고 새로고침하지 않으므로 think time을 둡니다.
    sleep(randomSleepSeconds());
}

export const handleSummary = createSummaryHandler('01-baseline');
