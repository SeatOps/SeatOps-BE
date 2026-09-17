package deachanPJ.deachan.domain.classroom.repository;

import deachanPJ.deachan.domain.classroom.entity.BlockedSeat;
import deachanPJ.deachan.domain.classroom.entity.Lecture;
import deachanPJ.deachan.domain.classroom.entity.Seat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface BlockedSeatRepository extends JpaRepository<BlockedSeat, Long> {

    boolean existsByLectureAndSeat(Lecture lecture, Seat seat);

    Optional<BlockedSeat> findByLectureAndSeat(Lecture lecture, Seat seat);

    @Transactional
    void deleteAllByLectureId(Long lectureId);

    List<BlockedSeat> findAllByLectureId(Long lectureId);

    long countByLectureId(Long lectureId);

    
}
