package deachanPJ.deachan.domain.classroom.controller;

import deachanPJ.deachan.domain.classroom.dto.request.ClassroomRequest;
import deachanPJ.deachan.domain.classroom.dto.request.ClassroomUpdateRequest;
import deachanPJ.deachan.domain.classroom.dto.response.classroom.ClassroomDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.classroom.ClassroomResponse;
import deachanPJ.deachan.domain.classroom.service.ClassroomService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminClassroomController {

    private final ClassroomService classroomService;

    // 강의실 + 좌석 등록
    @PostMapping("/classrooms")
    public ResponseEntity<ClassroomResponse> createClassroom(@Validated @RequestBody ClassroomRequest request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 강의실 생성 요청 - User: {}, Name: {}, Seats: {}", username, request.name(), request.totalSeat());

        ClassroomResponse response = classroomService.createClassroom(username, request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // 강의실 + 좌석 조회
    @GetMapping("/classrooms")
    public ResponseEntity<List<ClassroomResponse>> getAllClassrooms() {
        log.info("[Admin] 강의실 전체 목록 조회 요청");

        List<ClassroomResponse> responses = classroomService.getAllClassrooms();

        return ResponseEntity.ok(responses);
    }

    // 강의실 + 좌석 수정
    @PutMapping("/classrooms/{classroom_id}")
    public ResponseEntity<ClassroomResponse> updateClassroom(
            @PathVariable("classroom_id") Long id,
            @Validated @RequestBody ClassroomUpdateRequest request
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 강의실 수정 요청 - User: {}, ID: {}, ChangeTo: {}", username, id, request.name());

        ClassroomResponse response = classroomService.updateClassroom(username, id, request);

        return ResponseEntity.ok(response);
    }

    // 강의실 + 좌석 삭제
    @DeleteMapping("/classrooms/{classroom_id}")
    public ResponseEntity<ClassroomDeleteResponse> deleteClassroom(@PathVariable("classroom_id") Long id) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 강의실 삭제 요청 - User: {}, ID: {}", username, id);

        ClassroomDeleteResponse response = classroomService.deleteClassroom(username, id);

        return ResponseEntity.ok(response);
    }
}
