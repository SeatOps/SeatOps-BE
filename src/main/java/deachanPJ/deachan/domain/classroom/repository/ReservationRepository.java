package deachanPJ.deachan.domain.classroom.repository;

import deachanPJ.deachan.domain.classroom.entity.Lecture;
import deachanPJ.deachan.domain.classroom.entity.Reservation;
import deachanPJ.deachan.domain.user.entity.UserEntity;
import deachanPJ.deachan.domain.user.entity.enums.UserRoleType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
//특정 예약 반 예약자 조회 dto
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    boolean existsByLectureIdAndSeatId(Long lectureId, Long seatId);
    List<Reservation> findAllByLecture(Lecture lecture);
    void deleteById(Long id);

    @Modifying
    @Query("DELETE FROM Reservation r WHERE r.user = :user")
    void deleteByUser(@Param("user") UserEntity user);


    // 종료되지 않은 강의 예약 조회
    List<Reservation> findAllByUserAndLecture_EndTimeAfter(
            UserEntity user,
            LocalDateTime now
    );

    //좌석 현황 확인용
    long countByLectureId(Long lectureId);

    // 좌석에 잡힌 예약 존재 여부 확인
    boolean existsBySeatId(Long seatId);

    // 특정 강의의 모든 예약 삭제 (강의 삭제 시 사용)
    @Transactional
    void deleteAllByLectureId(Long lectureId);

    // 내 예약 조회 : OrderBy Id Desc: 최신 예약이 먼저 나오도록 정렬
    List<Reservation> findAllByUser_UsernameOrderByIdDesc(String username);

    // [수정/추가] 내 예약 조회: 수업 종료 시간(endTime)이 현재 시간(now)보다 이후인 것만 조회
    List<Reservation> findAllByUser_UsernameAndLecture_EndTimeAfterOrderByIdDesc(String username, LocalDateTime now);

    // [변경] 동적 정렬(Sort)을 지원하는 예약자 조회 메서드
    // 검색어가 없을 때
    List<Reservation> findByLectureIdAndUser_RoleType(Long lectureId, UserRoleType roleType, Sort sort);

    // [변경] 동적 정렬(Sort)을 지원하는 예약자 검색 메서드
    // 검색어가 있을 때
    List<Reservation> findByLectureIdAndUser_RoleTypeAndUser_NicknameContaining(
            Long lectureId,
            UserRoleType roleType,
            String nickname,
            Sort sort
    );

    // 해당 유저가 특정 강의에 이미 예약했는지 확인
    boolean existsByLectureIdAndUserId(Long lectureId, Long userId);

    // 해당 유저가 특정 강의에 이미 예약했느지 확인 - username(id)로
    boolean existsByLectureIdAndUserUsername(Long lectureId, String username);
}
