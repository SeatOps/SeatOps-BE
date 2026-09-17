package deachanPJ.deachan.domain.classroom.controller;

import deachanPJ.deachan.domain.classroom.dto.response.lecture.LectureDetailResponse;
import deachanPJ.deachan.domain.classroom.dto.response.seat.LectureWithSeatResponse;
import deachanPJ.deachan.domain.classroom.dto.response.seat.SeatStatusResponse;
import deachanPJ.deachan.domain.classroom.service.LectureService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/lectures")
@RequiredArgsConstructor
public class LectureController {

    private final LectureService lectureService;

    // 예약 등록 반 전체 조회
    @GetMapping("/list")
    public ResponseEntity<List<LectureDetailResponse>> getAllLectures() {

        // 현재 로그인한 사용자의 이름 가져오기
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Lecture] 강의 목록 조회 - User: {}", username);

        List<LectureDetailResponse> responses = lectureService.getAllLectures(username);

        return ResponseEntity.ok(responses);
    }

    // 예약 등록 반 상세 조회
    @GetMapping("/{lecture_id}")
    public ResponseEntity<LectureWithSeatResponse> getLecture(@PathVariable("lecture_id") Long id) {

        // 로그를 위해 유저 이름 추출 (기존 로직에는 없었지만 감사 로그용으로 추가)
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Lecture] 강의 상세 조회 - User: {}, LectureID: {}", username, id);

        // 통합 서비스 호출
        LectureWithSeatResponse response = lectureService.getLectureDetailWithSeats(username, id);

        return ResponseEntity.ok(response);
    }

}
