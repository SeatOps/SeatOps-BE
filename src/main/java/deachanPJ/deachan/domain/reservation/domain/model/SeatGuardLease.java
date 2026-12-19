package deachanPJ.deachan.domain.reservation.domain.model;

/** token이 없으면 Redis 장애로 가드를 건너뛰었고 DB 제약이 최종 판정한다. */
public record SeatGuardLease(boolean allowed, String token) {
    public static SeatGuardLease acquired(String token) {
        return new SeatGuardLease(true, token);
    }

    public static SeatGuardLease busy() {
        return new SeatGuardLease(false, null);
    }

    public static SeatGuardLease unavailable() {
        return new SeatGuardLease(true, null);
    }
}
