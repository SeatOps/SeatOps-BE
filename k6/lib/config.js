// lib/config.js
// ------------------------------------------------------------
// k6 스크립트에서 공통으로 사용하는 설정 모음입니다.
//
// 설계 의도:
// - 각 스크립트마다 URL, 계정 규칙, 좌석 선택 성향을 중복 작성하지 않는다.
// - 환경 변수로 테스트 조건을 바꾸는 습관을 만든다.
// - 아래 "시드 데이터와 맞춰야 하는 값"은 k6/seed/seed.sql과 짝이다. 한쪽을 바꾸면 다른 쪽도 맞춘다.
// ------------------------------------------------------------

// BASE_URL은 테스트 대상 서버 주소입니다.
// PowerShell 예시:
//   $env:BASE_URL='http://localhost:8080'
//   k6 run .\k6\scripts\01-baseline.js
export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

// --- 시드 데이터(k6/seed/seed.sql)와 맞춰야 하는 값 ---
// 테스트 계정은 lt_user_001 ~ lt_user_300, 비밀번호는 모두 동일하다.
export const LT_USER_PREFIX = 'lt_user_';
export const LT_PASSWORD = __ENV.LT_PASSWORD || 'Loadtest1234!';
// 테스트 강의는 'LT-ROOM' 강의실에 열린 강의를 /api/lectures/list에서 찾아 쓴다.
// 직접 지정하고 싶으면 $env:LECTURE_ID='1'
export const LT_CLASSROOM_NAME = 'LT-ROOM';
export const LECTURE_ID = __ENV.LECTURE_ID ? Number(__ENV.LECTURE_ID) : null;

// --- 좌석 선택 성향 ---
// 실제 학생들은 좌석을 고르게 고르지 않고 앞자리/선호 자리에 몰린다.
// 같은 좌석에 동시 예약이 몰려야 비관적 락 경합(가설②)이 재현되므로,
// 앞 번호 HOT_SEAT_COUNT개를 "인기 좌석"으로 보고 HOT_SEAT_RATIO 확률로 그 안에서 고른다.
export const HOT_SEAT_COUNT = Number(__ENV.HOT_SEAT_COUNT || 10);
export const HOT_SEAT_RATIO = Number(__ENV.HOT_SEAT_RATIO || 0.7);

// "이미 예약된 좌석"으로 실패하면 학생은 좌석 현황을 새로고침하고 다른 자리를 다시 누른다.
// 무한 재시도는 현실적이지 않으므로 상한을 둔다.
export const MAX_RESERVE_RETRY = Number(__ENV.MAX_RESERVE_RETRY || 5);

// 오픈 전 학생들이 예약 페이지를 새로고침하는 간격(초)
export const POLL_INTERVAL_SECONDS = Number(__ENV.POLL_INTERVAL_SECONDS || 1);

// 사용자가 요청 사이에 쉬는 시간을 단순화한 값입니다.
export const MIN_SLEEP_SECONDS = Number(__ENV.MIN_SLEEP_SECONDS || 1);
export const MAX_SLEEP_SECONDS = Number(__ENV.MAX_SLEEP_SECONDS || 3);

// 결과 파일 이름 prefix입니다. 여러 번 실행할 때 덮어쓰기를 피하려면 RESULT_NAME을 바꿉니다.
//   $env:RESULT_NAME='open-rush-50vu-before'
export const RESULT_NAME = __ENV.RESULT_NAME || 'k6-result';

// index는 1부터 시작한다: 1 -> lt_user_001
export function ltUsername(index) {
    return `${LT_USER_PREFIX}${String(index).padStart(3, '0')}`;
}

export function randomInt(min, max) {
    return Math.floor(Math.random() * (max - min + 1)) + min;
}

export function randomSleepSeconds() {
    return Math.random() * (MAX_SLEEP_SECONDS - MIN_SLEEP_SECONDS) + MIN_SLEEP_SECONDS;
}

// 좌석 현황 응답(seats 배열)에서 예약할 좌석 번호를 고른다. 남은 좌석이 없으면 null.
export function pickSeatNumber(seats) {
    if (!seats || seats.length === 0) {
        return null;
    }

    const available = seats.filter((seat) => seat.status === 'AVAILABLE');
    if (available.length === 0) {
        return null;
    }

    const hotSeatNumbers = seats.slice(0, HOT_SEAT_COUNT).map((seat) => seat.seatNumber);
    const hotAvailable = available.filter((seat) => hotSeatNumbers.indexOf(seat.seatNumber) !== -1);

    const pool = hotAvailable.length > 0 && Math.random() < HOT_SEAT_RATIO ? hotAvailable : available;
    return pool[randomInt(0, pool.length - 1)].seatNumber;
}
