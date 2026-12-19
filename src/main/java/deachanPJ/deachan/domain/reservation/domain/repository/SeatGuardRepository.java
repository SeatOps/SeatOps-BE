package deachanPJ.deachan.domain.reservation.domain.repository;

import deachanPJ.deachan.domain.reservation.domain.model.SeatGuardLease;

public interface SeatGuardRepository {
    SeatGuardLease acquire(Long academyId, Long sessionId, Long seatId);
    void release(Long academyId, Long sessionId, Long seatId, SeatGuardLease lease);
}
