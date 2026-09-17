package deachanPJ.deachan.domain.classroom.service;

import deachanPJ.deachan.domain.classroom.dto.response.reservation.ReservationAdminResponse;
import deachanPJ.deachan.domain.classroom.dto.response.reservation.ReservationDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.reservation.ReservationResponse;
import deachanPJ.deachan.domain.classroom.dto.response.reservation.ReservationUpdateResponse;
import deachanPJ.deachan.domain.classroom.dto.response.seat.BlockSeatResponse;
import deachanPJ.deachan.domain.classroom.dto.response.user.MyReservationCancelResponse;
import deachanPJ.deachan.domain.classroom.dto.response.user.MyReservationResponse;
import deachanPJ.deachan.domain.classroom.entity.BlockedSeat;
import deachanPJ.deachan.domain.classroom.entity.Lecture;
import deachanPJ.deachan.domain.classroom.entity.Reservation;
import deachanPJ.deachan.domain.classroom.entity.Seat;
import deachanPJ.deachan.domain.classroom.repository.BlockedSeatRepository;
import deachanPJ.deachan.domain.classroom.repository.LectureRepository;
import deachanPJ.deachan.domain.classroom.repository.ReservationRepository;
import deachanPJ.deachan.domain.classroom.repository.SeatRepository;
import deachanPJ.deachan.domain.global.exception.ReservationTimeException;
import deachanPJ.deachan.domain.user.entity.UserEntity;
import deachanPJ.deachan.domain.user.entity.enums.UserRoleType;
import deachanPJ.deachan.domain.user.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

import static org.springframework.data.jpa.repository.query.KeysetScrollSpecification.createSort;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    private final LectureRepository lectureRepository;
    private final SeatRepository seatRepository;
    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final BlockedSeatRepository blockedSeatRepository;

    // 해당 예약에 이미 좌석을 선택했을 경우에는 안되게 막기.
    @Transactional
    public ReservationResponse reserveSeat(String username, Long lectureId, String seatNumber) {

        log.info("[Reservation] 예약 시도 - User: {}, LectureID: {}, Seat: {}", username, lectureId, seatNumber);

        // 1. 유저 조회
        UserEntity user = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없거나 정지된 계정입니다."));

        // 2. 강의 조회
        Lecture lecture = lectureRepository.findById(lectureId)
                .orElseThrow(() -> new IllegalArgumentException("강의를 찾을 수 없습니다."));

        // 예약 가능 시간 검증 로직 (핵심 수정)
        LocalDateTime now = LocalDateTime.now();

        // 오픈 전일 때, 코드: NOT_OPEN_YET
        if (now.isBefore(lecture.getReservationOpenAt())) {
            log.warn("[Reservation] 예약 실패 (오픈 전) - User: {}", username);
            // 에러 코드 "NOT_OPEN_YET" 추가
            throw new ReservationTimeException("예약 가능한 기간이 아닙니다.", "NOT_OPEN_YET");
        }

        // 마감됐을 때, 코드: CLOSED
        if (now.isAfter(lecture.getReservationCloseAt())) {
            log.warn("[Reservation] 예약 실패 (마감됨) - User: {}", username);
            // 에러 코드 "CLOSED" 추가
            throw new ReservationTimeException("예약 신청 기간이 마감되었습니다.", "CLOSED");
        }

        // 중복 예약 체크 (1인 1강의 제한)
        if (reservationRepository.existsByLectureIdAndUserId(lectureId, user.getId())) {
            log.warn("[Reservation] 예약 실패 (이미 예약됨) - User: {}, LectureID: {}", username, lectureId);
            throw new IllegalStateException("이미 이 강의에 예약된 내역이 있습니다. (1인 1좌석만 예약 가능)");
        }

        Long classroomId = lecture.getClassroom().getId();

        // 3. 좌석 조회
        Seat seat = seatRepository.findByClassroomAndSeatNumber(classroomId, seatNumber)
                .orElseThrow(() -> new IllegalArgumentException("해당 좌석이 존재하지 않습니다."));

        // 4. 강의별 막힌 좌석 체크
        if (blockedSeatRepository.existsByLectureAndSeat(lecture, seat)) {
            log.warn("[Reservation] 예약 실패 (막힌 좌석) - User: {}, LectureID: {}, Seat: {}", username, lectureId, seatNumber);
            throw new IllegalStateException("현재 이 강의에서 막힌 좌석입니다.");
        }

        // 5. 비관적 락으로 좌석 다시 조회
        Seat lockedSeat = seatRepository.findByIdWithLock(seat.getId())
                .orElseThrow(() -> new IllegalStateException("좌석 정보를 찾을 수 없습니다."));

        // 6. 이미 예약된 좌석인지 확인
        if (reservationRepository.existsByLectureIdAndSeatId(lectureId, lockedSeat.getId())) {
            log.warn("[Reservation] 예약 실패 (이미 선점됨) - User: {}, LectureID: {}, Seat: {}", username, lectureId, seatNumber);
            throw new IllegalStateException("이미 예약된 좌석입니다.");
        }

        // 7. 예약 생성
        try {
            Reservation reservation = Reservation.builder()
                    .user(user)
                    .lecture(lecture)
                    .seat(lockedSeat)
                    .build();

            reservationRepository.saveAndFlush(reservation);

            log.info("[Reservation] 예약 성공 - ID: {}, User: {}, Seat: {}", reservation.getId(), username, seatNumber);

            return ReservationResponse.from(reservation, "좌석 예약 완료");

        } catch (DataIntegrityViolationException e) {
            log.warn("[Reservation] 예약 실패 (동시성 충돌) - User: {}, Seat: {}", username, seatNumber);
            throw new IllegalStateException("이미 다른 사용자가 해당 좌석을 예약했습니다.", e);
        }
    }

    // 특정 예약 반 예약자 조회
    @Transactional(readOnly = true)
    public List<ReservationAdminResponse> getReservationsByLecture(
            String adminUsername,
            Long lectureId,
            String nickname,
            String sortBy, // "time" (예약시간) or "seat" (좌석번호)
            String direction // "asc" or "desc"
    ) {

        // 관리자 권한 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(adminUsername, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 강의 존재 여부 확인
        Lecture lecture = lectureRepository.findById(lectureId)
                .orElseThrow(() -> new IllegalArgumentException("강의를 찾을 수 없습니다."));

        // 정렬 조건 생성
        Sort sort = createSort(sortBy, direction);

        // 조회 실행
        List<Reservation> reservations;

        // 관리자 조회 (검색어가 있을 때만 로그 남겨도 좋음)
        if (nickname != null && !nickname.isBlank()) {
            // 검색어가 있는 경우 + 정렬 적용
            reservations = reservationRepository.findByLectureIdAndUser_RoleTypeAndUser_NicknameContaining(
                    lectureId,
                    UserRoleType.USER,
                    nickname,
                    sort
            );
            log.info("[Reservation] 관리자 검색 조회 - Admin: {}, LectureID: {}, Search: {}, Sort: {}/{}",
                    adminUsername, lectureId, nickname, sortBy, direction);
        } else {
            // 검색어가 없는 경우 + 정렬 적용
            reservations = reservationRepository.findByLectureIdAndUser_RoleType(
                    lectureId,
                    UserRoleType.USER,
                    sort
            );
        }

        return reservations.stream()
                .map(reservation -> ReservationAdminResponse.from(reservation, "예약자 조회 성공"))
                .toList();
    }

    // [내부 메서드] 정렬 객체 생성 메서드
    private Sort createSort(String sortBy, String direction) {
        // 기본값 설정 (입력이 없으면 최신 예약순)
        if (sortBy == null || sortBy.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "reservedAt");
        }

        // 방향 설정 (asc/desc)
        Sort.Direction dir = (direction != null && direction.equalsIgnoreCase("asc"))
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        // 정렬 기준 컬럼 매핑
        String property;
        switch (sortBy) {
            case "seat":
                // [변경] seatNumber(문자열) 대신 seat.id(숫자 PK)로 정렬!
                // Reservation 엔티티가 Seat 객체를 가지고 있으므로 탐색 가능
                property = "seat.id";
                break;
            case "time":
            default:
                property = "reservedAt"; // Reservation 엔티티의 필드명 (혹은 id)
                break;
        }

        return Sort.by(dir, property);
    }

    //특정 반 예약자 삭제
    @Transactional
    public ReservationDeleteResponse deleteReservation(String adminUsername, Long reservationId) {

        // 1. 관리자 권한 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(adminUsername, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 2. 예약 존재 여부 확인
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("예약을 찾을 수 없습니다."));

        // 이미 종료된 강의인지 체크
        if (LocalDateTime.now().isAfter(reservation.getLecture().getEndTime())) {
            log.warn("[Reservation] 관리자 취소 실패 (강의 종료됨) - Admin: {}, ResID: {}", adminUsername, reservationId);
            throw new IllegalStateException("이미 종료된 강의의 예약은 취소할 수 없습니다.");
        }

        Long deletedId = reservation.getId();

        reservationRepository.delete(reservation);

        log.info("[Reservation] 관리자 강제 취소 - Admin: {}, ReservationID: {}", adminUsername, deletedId);

        return ReservationDeleteResponse.of(deletedId);
    }

    // 관리자 - 특정 반 예약자 좌석 변경
    @Transactional
    public ReservationUpdateResponse updateReservationSeat(String adminUsername, Long reservationId, String newSeatNumber) {

        // 관리자 권한 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(adminUsername, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 예약 조회
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("예약을 찾을 수 없습니다."));

        // 이미 종료된 강의인지 체크
        if (LocalDateTime.now().isAfter(reservation.getLecture().getEndTime())) {
            log.warn("[Reservation] 관리자 변경 실패 (강의 종료됨) - Admin: {}, ResID: {}", adminUsername, reservationId);
            throw new IllegalStateException("이미 종료된 강의의 예약은 변경할 수 없습니다.");
        }

        Lecture lecture = reservation.getLecture();
        Long classroomId = lecture.getClassroom().getId();

        // 새 좌석 엔티티 조회
        Seat seat = seatRepository.findByClassroomAndSeatNumber(classroomId, newSeatNumber)
                .orElseThrow(() -> new IllegalArgumentException("해당 좌석이 존재하지 않습니다."));

        // 막힌 좌석 확인
        if (blockedSeatRepository.existsByLectureAndSeat(lecture, seat)) {
            log.warn("[Reservation] 관리자 변경 실패 (막힘) - Admin: {}, Seat: {}", adminUsername, newSeatNumber);
            throw new IllegalStateException("이동하려는 좌석은 관리자에 의해 막힌 좌석입니다.");
        }

        // 비관적 락으로 좌석 다시 조회
        Seat lockedSeat = seatRepository.findByIdWithLock(seat.getId())
                .orElseThrow(() -> new IllegalStateException("좌석 정보를 찾을 수 없습니다."));

        // 같은 강의에서 이미 그 좌석이 다른 사람에게 예약됐는지 체크
        if (reservationRepository.existsByLectureIdAndSeatId(lecture.getId(), lockedSeat.getId())) {
            log.warn("[Reservation] 관리자 변경 실패 (선점됨) - Admin: {}, Seat: {}", adminUsername, newSeatNumber);
            throw new IllegalStateException("이미 예약된 좌석입니다.");
        }

        // 예약의 좌석을 새 좌석으로 변경
        reservation.updateSeat(lockedSeat);

        log.info("[Reservation] 관리자 좌석 변경 - Admin: {}, ReservationID: {}, NewSeat: {}", adminUsername, reservationId, newSeatNumber);

        return ReservationUpdateResponse.from(reservation, "좌석 변경이 완료되었습니다.");
    }

    //자리 막기/ 해제 <- 현재 이 기능 사용X
    @Transactional
    public BlockSeatResponse blockSeat(String adminUsername, Long lectureId, String seatNumber) {

        // 관리자 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(adminUsername, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));
        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 기능입니다.");
        }

        // 강의/좌석 조회
        Lecture lecture = lectureRepository.findById(lectureId)
                .orElseThrow(() -> new IllegalArgumentException("강의를 찾을 수 없습니다."));

        Long classroomId = lecture.getClassroom().getId();

        Seat seat = seatRepository.findByClassroomAndSeatNumber(classroomId, seatNumber)
                .orElseThrow(() -> new IllegalArgumentException("해당 좌석이 존재하지 않습니다."));

        // 이미 막혀 있으면 무시
        if (blockedSeatRepository.existsByLectureAndSeat(lecture, seat)) {
            return BlockSeatResponse.builder()
                    .seatId(seat.getId())
                    .seatNumber(seat.getSeatNumber())
                    .message("이미 막혀있는 좌석입니다. (정보 반환)")
                    .build();
        }

        // 막기
        BlockedSeat blockedSeat = new BlockedSeat(lecture, seat);
        blockedSeatRepository.save(blockedSeat);

        log.info("[Reservation] 좌석 막기 - Admin: {}, LectureID: {}, Seat: {}", adminUsername, lectureId, seatNumber);

        return BlockSeatResponse.from(seat, "좌석이 성공적으로 막혔습니다.");
    }

    // 자리 해제
    @Transactional
    public BlockSeatResponse unblockSeat(String adminUsername, Long lectureId, String seatNumber) {

        // 관리자 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(adminUsername, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));
        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 기능입니다.");
        }

        // 강의/좌석 조회
        Lecture lecture = lectureRepository.findById(lectureId)
                .orElseThrow(() -> new IllegalArgumentException("강의를 찾을 수 없습니다."));

        Long classroomId = lecture.getClassroom().getId();

        Seat seat = seatRepository.findByClassroomAndSeatNumber(classroomId, seatNumber)
                .orElseThrow(() -> new IllegalArgumentException("해당 좌석이 존재하지 않습니다."));

        // 막힌 좌석 row 찾기
        BlockedSeat blockedSeat = blockedSeatRepository.findByLectureAndSeat(lecture, seat)
                .orElseThrow(() -> new IllegalArgumentException("막힌 좌석이 아닙니다."));

        // 해제
        blockedSeatRepository.delete(blockedSeat);

        log.info("[Reservation] 좌석 해제 - Admin: {}, LectureID: {}, Seat: {}", adminUsername, lectureId, seatNumber);

        return BlockSeatResponse.from(seat, "좌석이 성공적으로 해제되었습니다.");
    }

    // 내 예약 조회
    @Transactional(readOnly = true)
    public List<MyReservationResponse> getMyReservations(String username) {

        // 유저 존재 확인
        if (!userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("유저를 찾을 수 없습니다.");
        }

        // 현재 시간 구하기
        LocalDateTime now = LocalDateTime.now();

        // 수업 종료 시간이 지나지 않은 예약 내역만 최신순 조회
        List<Reservation> reservations =
                reservationRepository.findAllByUser_UsernameAndLecture_EndTimeAfterOrderByIdDesc(username, now);


        // 각 예약별 추가 정보 계산 및 DTO 변환
        return reservations.stream()
                .map(reservation -> {
                    Long lectureId = reservation.getLecture().getId();
                    Long classroomId = reservation.getLecture().getClassroom().getId();

                    // 해당 강의실의 총 좌석 수 조회
                    long totalSeatsCount = seatRepository.countByClassroomId(classroomId);

                    // 해당 강의의 현재 총 예약자 수 조회
                    long reservedSeatsCount = reservationRepository.countByLectureId(lectureId);

                    return MyReservationResponse.from(reservation, totalSeatsCount, reservedSeatsCount);
                })
                .toList();
    }

    // 내 예약 취소
    @Transactional
    public MyReservationCancelResponse cancelMyReservation(String username, Long reservationId) {

        // 유저 조회
        UserEntity user = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        // 삭제할 예약 조회
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("예약 정보를 찾을 수 없습니다."));

        // 본인 확인 (남의 예약 취소 방지)
        // 로그인한 유저의 ID와 예약 정보에 기록된 유저의 ID가 다르면 거부
        if (!reservation.getUser().getId().equals(user.getId())) {
            log.warn("[Reservation] 타인 예약 취소 시도 - User: {}, TargetResID: {}", username, reservationId);
            throw new AccessDeniedException("본인의 예약만 취소할 수 있습니다.");
        }

        // 삭제 수행
        Long deletedId = reservation.getId();
        reservationRepository.delete(reservation);
        log.info("[Reservation] 내 예약 취소 완료 - User: {}, ReservationID: {}", username, deletedId);
        return MyReservationCancelResponse.of(deletedId);
    }

    // 내 예약 수정 (학생용)
    @Transactional
    public ReservationUpdateResponse updateMyReservationSeat(String username, Long reservationId, String newSeatNumber) {

        log.info("[Reservation] 내 예약 변경 시도 - User: {}, ResID: {}, To: {}", username, reservationId, newSeatNumber);
        // 유저 조회
        UserEntity user = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        // 예약 정보 조회
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("예약을 찾을 수 없습니다."));

        // 본인 확인
        if (!reservation.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("본인의 예약만 변경할 수 있습니다.");
        }

        // 예약 변경 가능 시간 검증 (커스텀 에러 적용)
        Lecture lecture = reservation.getLecture();
        LocalDateTime now = LocalDateTime.now();

        // 오픈 전
        if (now.isBefore(lecture.getReservationOpenAt())) {
            log.warn("[Reservation] 예약 변경 실패 (오픈 전) - User: {}, Current: {}", username, now);
            throw new ReservationTimeException("아직 예약 변경 기간이 아닙니다.", "NOT_OPEN_YET");
        }

        // 마감 후
        if (now.isAfter(lecture.getReservationCloseAt())) {
            log.warn("[Reservation] 예약 변경 실패 (마감됨) - User: {}, Current: {}", username, now);
            throw new ReservationTimeException("예약 변경 기간이 마감되었습니다.", "CLOSED");
        }

        Long classroomId = lecture.getClassroom().getId();

        // 변경할 새 좌석 조회
        Seat seat = seatRepository.findByClassroomAndSeatNumber(classroomId, newSeatNumber)
                .orElseThrow(() -> new IllegalArgumentException("해당 좌석이 존재하지 않습니다."));

        // 막힌 좌석인지 체크
        if (blockedSeatRepository.existsByLectureAndSeat(lecture, seat)) {
            log.warn("[Reservation] 변경 실패 (막힘) - User: {}, Seat: {}", username, newSeatNumber);
            throw new IllegalStateException("이동하려는 좌석은 예약이 불가능한 좌석입니다.");
        }

        // 동시성 제어
        // 비관적 락 걸기
        Seat lockedSeat = seatRepository.findByIdWithLock(seat.getId())
                .orElseThrow(() -> new IllegalStateException("좌석 정보를 찾을 수 없습니다."));

        // 중복 예약 확인
        if (reservationRepository.existsByLectureIdAndSeatId(lecture.getId(), lockedSeat.getId())) {
            log.warn("[Reservation] 변경 실패 (선점됨) - User: {}, Seat: {}", username, newSeatNumber);
            throw new IllegalStateException("이미 예약된 좌석입니다.");
        }

        reservation.updateSeat(lockedSeat);

        log.info("[Reservation] 내 예약 변경 완료 - User: {}, ResID: {}, NewSeat: {}", username, reservationId, newSeatNumber);

        return ReservationUpdateResponse.from(reservation, "좌석 변경이 완료되었습니다.");
    }


}
