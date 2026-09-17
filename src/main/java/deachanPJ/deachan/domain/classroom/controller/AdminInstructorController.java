package deachanPJ.deachan.domain.classroom.controller;

import deachanPJ.deachan.domain.classroom.dto.request.InstructorRequest;
import deachanPJ.deachan.domain.classroom.dto.response.instructor.InstructorDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.instructor.InstructorResponse;
import deachanPJ.deachan.domain.classroom.service.InstructorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminInstructorController {

    private final InstructorService instructorService;

    // 강사 등록
    @PostMapping("/instructors")
    public ResponseEntity<InstructorResponse> createInstructor(@RequestBody InstructorRequest request) {

        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 강사 등록 요청 - User: {}, Name: {}", username, request.name());

        InstructorResponse response = instructorService.createInstructor(username, request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // 강사 전체 조회
    @GetMapping("/instructors")
    public ResponseEntity<List<InstructorResponse>> getAllInstructors() {

        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 강사 전체 목록 조회 - User: {}", username);

        List<InstructorResponse> responses = instructorService.getAllInstructors(username);

        return ResponseEntity.ok(responses);
    }

    // 강사 수정
    @PutMapping("/instructors/{instructor_id}")
    public ResponseEntity<InstructorResponse> updateInstructor(
            @PathVariable("instructor_id") Long id,
            @RequestBody InstructorRequest request // 또는 InstructorUpdateRequest
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 강사 정보 수정 요청 - User: {}, ID: {}, NewName: {}", username, id, request.name());

        InstructorResponse response = instructorService.updateInstructor(username, id, request.name());

        return ResponseEntity.ok(response);
    }


    // 강사 삭제
    @DeleteMapping("/instructors/{instructor_id}")
    public ResponseEntity<InstructorDeleteResponse> deleteInstructor(@PathVariable("instructor_id") Long id) {

        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 강사 삭제 요청 - User: {}, ID: {}", username, id);

        InstructorDeleteResponse response = instructorService.deleteInstructor(username, id);


        return ResponseEntity.ok(response);
    }
}
