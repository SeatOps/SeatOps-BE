package deachanPJ.deachan.domain.classroom.controller;

import deachanPJ.deachan.domain.classroom.dto.request.*;
import deachanPJ.deachan.domain.classroom.dto.response.lecture.LectureDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.lecture.LectureDetailResponse;
import deachanPJ.deachan.domain.classroom.dto.response.lecture.LectureResponse;
import deachanPJ.deachan.domain.classroom.dto.response.lecture.LectureUpdateResponse;
import deachanPJ.deachan.domain.classroom.dto.response.reservation.ReservationAdminResponse;
import deachanPJ.deachan.domain.classroom.dto.response.reservation.ReservationDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.reservation.ReservationUpdateResponse;
import deachanPJ.deachan.domain.classroom.dto.response.seat.BlockSeatResponse;
import deachanPJ.deachan.domain.classroom.dto.response.user.AdminUserResponse;
import deachanPJ.deachan.domain.classroom.service.*;
import deachanPJ.deachan.domain.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final LectureService lectureService;
    private final UserService userService;
    private final ReservationService reservationService;

    // 예약 반 등록
    @PostMapping("/lectures")
    public ResponseEntity<LectureResponse> createLecture(@RequestBody LectureCreateRequest request) {
        // 현재 로그인한 사용자의 ID(username) 추출
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 강의 생성 요청 - User: {}, SubjectID: {}, InstructorID: {}",
                username, request.subjectId(), request.instructorId());

        LectureResponse response = lectureService.createLecture(username, request);

        // 그대로 반환 (가장 깔끔함)
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // (PC버전, 관리자) 등록 예약 반 전체 조회
    @GetMapping("/lectures/all")
    public ResponseEntity<Page<LectureDetailResponse>> getAllLecturesForAdmin(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "5") int size
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        Page<LectureDetailResponse> response = lectureService.getAllLecturesForAdmin(username, page, size);

        return ResponseEntity.ok(response);
    }

    // 예약 반 정보 상세 조회 (첫 번째 페이지, 과목, 강사, 강의실 등등)
    @GetMapping("/lectures/{lecture_id}")
    public ResponseEntity<LectureDetailResponse> getLecture(@PathVariable("lecture_id") Long id) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        // [로그] 상세 조회
        log.info("[Admin] 강의 상세 조회 - User: {}, LectureID: {}", username, id);

        // 서비스 호출
        LectureDetailResponse response = lectureService.getLectureForAdmin(username, id);

        return ResponseEntity.ok(response);
    }

    // 예약 반 수정 (첫 번째 페이지 + 두 번째 페이지 한번에)
    @PutMapping("/lectures/{lecture_id}")
    public ResponseEntity<LectureUpdateResponse> updateLecture(
            @PathVariable("lecture_id") Long id,
            @RequestBody LectureUpdateRequest request
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        // [로그] 수정 요청
        log.info("[Admin] 강의 수정 요청 - User: {}, LectureID: {}", username, id);

        LectureUpdateResponse response = lectureService.updateLecture(username, id, request);

        return ResponseEntity.ok(response);
    }


    // 에약 반 삭제
    @DeleteMapping("/lectures/{lecture_id}")
    public ResponseEntity<LectureDeleteResponse> deleteLecture(@PathVariable("lecture_id") Long id) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        // [로그] 삭제 요청 (중요)
        log.info("[Admin] 강의 삭제 요청 - User: {}, LectureID: {}", username, id);

        LectureDeleteResponse response = lectureService.deleteLecture(username, id);

        return ResponseEntity.ok(response);
    }

    // 특정 반 예약 자리 막기 / 해제 기능은 현재 사용하지는 않음 <- 예약반 등록 / 수정에서 한번에 처리
    // 특정 예약 반 자리 막기
    @PostMapping("/lectures/{lecture_id}/blocked-seats")
    public ResponseEntity<BlockSeatResponse> blockSeat(
            @PathVariable("lecture_id") Long lectureId,
            @RequestBody BlockSeatRequest request
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        // 좌석 막기
        log.info("[Admin] 좌석 막기 요청 - User: {}, LectureID: {}, Seat: {}", username, lectureId, request.seatNumber());

        BlockSeatResponse response = reservationService.blockSeat(username, lectureId, request.seatNumber()); // [수정: 서비스 호출]

        return ResponseEntity.ok(response);
    }

    // 특정 예약 반 자리 막기 해제
    @DeleteMapping("/lectures/{lecture_id}/blocked-seats")
    public ResponseEntity<BlockSeatResponse> unblockSeat(
            @PathVariable("lecture_id") Long lectureId,
            @RequestBody BlockSeatRequest request
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        // 좌석 막기 해제
        log.info("[Admin] 좌석 막기 해제 요청 - User: {}, LectureID: {}, Seat: {}", username, lectureId, request.seatNumber());

        BlockSeatResponse response = reservationService.unblockSeat(username, lectureId, request.seatNumber()); // [수정: 서비스 호출]

        return ResponseEntity.ok(response);
    }


    // 특정 예약 반 예약자 조회
    @GetMapping("/lectures/{lecture_id}/reservations")
    public ResponseEntity<List<ReservationAdminResponse>> getLectureReservations(
            @PathVariable("lecture_id") Long lectureId,
            @RequestParam(name = "nickname", required = false) String nickname,
            // 정렬 옵션 받기 (기본값: 예약시간 내림차순)
            @RequestParam(name = "sortBy", defaultValue = "time") String sortBy,
            @RequestParam(name = "direction", defaultValue = "desc") String direction
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 예약자 명단 조회 - User: {}, LectureID: {}, Search: {}", username, lectureId, nickname);

        List<ReservationAdminResponse> responses = reservationService.getReservationsByLecture(
                username,
                lectureId,
                nickname,
                sortBy,
                direction
        );

        return ResponseEntity.ok(responses);
    }


    // 특정 예약 반 예약자 수정
    @PutMapping("/reservations/{reservation_id}")
    public ResponseEntity<ReservationUpdateResponse> updateReservation(
            @PathVariable("reservation_id") Long reservationId,
            @RequestBody ReservationUpdateRequest request
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 예약 좌석 변경 요청 - User: {}, ReservationID: {}, ToSeat: {}", username, reservationId, request.seatNumber());

        // 서비스에서 변경된 예약 정보를 받아옴
        ReservationUpdateResponse response =
                reservationService.updateReservationSeat(username, reservationId, request.seatNumber());

        // 200 OK와 함께 데이터 반환
        return ResponseEntity.ok(response);
    }


    // 특정 예약 반 예약자 삭제
    @DeleteMapping("/reservations/{reservation_id}")
    public ResponseEntity<ReservationDeleteResponse> deleteReservation(
            @PathVariable("reservation_id") Long reservationId
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 예약 강제 취소 요청 - User: {}, ReservationID: {}", username, reservationId);

        ReservationDeleteResponse response = reservationService.deleteReservation(username, reservationId);

        return ResponseEntity.ok(response);
    }



     // [관리자] 승인된 전체 학생 조회
    @GetMapping("/users")
    public ResponseEntity<List<AdminUserResponse>> getAllUsers(
            @RequestParam(defaultValue = "date") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @RequestParam(required = false) String keyword
    ) {
        // 1. 현재 로그인한 관리자 아이디 추출
        String adminUsername = SecurityContextHolder.getContext().getAuthentication().getName();

        // 2. 요청 로그 출력
        log.info("[Admin] 전체 회원 조회 요청 - Admin: {}, Sort: {}, Direction: {}, Search: {}",
                adminUsername, sortBy, direction, keyword);

        // 3. 서비스 호출 (adminUsername 전달)
        List<AdminUserResponse> response = userService.getApprovedUsers(sortBy, direction, keyword, adminUsername);

        return ResponseEntity.ok(response);
    }


     // [관리자] 가입 승인 대기 유저 조회
    @GetMapping("/users/pending")
    public ResponseEntity<List<AdminUserResponse>> getUnapprovedUsers(
            @RequestParam(defaultValue = "date") String sortBy,
            @RequestParam(defaultValue = "asc") String direction
    ) {
        String adminUsername = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 승인 대기 유저 조회 요청 - Admin: {}", adminUsername);

        List<AdminUserResponse> response = userService.getUnapprovedUsers(sortBy, direction, adminUsername);

        return ResponseEntity.ok(response);
    }

    // 미승인 유저 승인 기능
    @PatchMapping("/users/{user_id}/approve")
    public ResponseEntity<String> approveUser(@PathVariable("user_id") Long userId) {
        // 현재 로그인한 관리자 아이디 추출
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 유저 가입 승인 - Admin: {}, TargetUserID: {}", username, userId);

        userService.approveUser(username, userId);

        return ResponseEntity.ok("가입이 승인되었습니다.");
    }

    // 미승인 유저 거절
    @DeleteMapping("/users/{user_id}/reject")
    public ResponseEntity<String> rejectUser(@PathVariable("user_id") Long userId) {
        // 현재 로그인한 관리자 아이디 추출
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 유저 가입 거절 - Admin: {}, TargetUserID: {}", username, userId);

        userService.rejectUser(username, userId);

        return ResponseEntity.ok("가입 거절 및 해당 계정 삭제가 완료되었습니다.");
    }

    // 관리자 회원 탈퇴 기능
    @DeleteMapping("/users/{user_id}")
    public ResponseEntity<String> kickUser(@PathVariable("user_id") Long userId) {

        // 수행한 관리자 정보 (로그용)
        String adminUsername = SecurityContextHolder.getContext().getAuthentication().getName();

        log.warn("[Admin] 회원 강제 탈퇴 실행 - Admin: {}, TargetID: {}", adminUsername, userId);

        // 변경된 서비스 메서드 호출 (ID 기반)
        userService.kickUser(adminUsername, userId);

        return ResponseEntity.ok("관리자가 해당 회원을 삭제하였습니다.");
    }
}
