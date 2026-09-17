package deachanPJ.deachan.domain.classroom.repository;

import deachanPJ.deachan.domain.classroom.entity.Classroom;
import deachanPJ.deachan.domain.classroom.entity.Seat;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    // 601호 안에서 좌석번호로 찾기
    @Query("select s from Seat s " +
            "where s.classroom.id = :classroomId " +
            "and s.seatNumber = :seatNumber")
    Optional<Seat> findByClassroomAndSeatNumber(
            @Param("classroomId") Long classroomId,
            @Param("seatNumber") String seatNumber
    );

    // 좌석 예약되는 순간에 좌석에다가 비관적 락 거는 코드임
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seat s where s.id = :seatId")
    Optional<Seat> findByIdWithLock(@Param("seatId") Long seatId);

    //좌석 현황 확인용
    int countByClassroomId(Long classroomId);

    @Transactional
    void deleteByClassroomId(Long classroomId);

    List<Seat> findAllByClassroomId(Long classroomId);

    // 특정 강의실에 속한 모든 좌석 리스트 조회
    List<Seat> findByClassroom(Classroom classroom);
}
