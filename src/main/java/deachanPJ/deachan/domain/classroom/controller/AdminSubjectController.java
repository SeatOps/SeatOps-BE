package deachanPJ.deachan.domain.classroom.controller;

import deachanPJ.deachan.domain.classroom.dto.request.SubjectRequest;
import deachanPJ.deachan.domain.classroom.dto.response.subject.SubjectDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.subject.SubjectResponse;
import deachanPJ.deachan.domain.classroom.service.SubjectService;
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
public class AdminSubjectController {

    private final SubjectService subjectService;


    // 과목 등록
    @PostMapping("/subjects")
    public ResponseEntity<SubjectResponse> createSubject(@RequestBody SubjectRequest request) {

        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 과목 등록 요청 - User: {}, SubjectName: {}", username, request.name());

        SubjectResponse response = subjectService.createSubject(username, request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // 과목 전체 조회
    @GetMapping("/subjects")
    public ResponseEntity<List<SubjectResponse>> getAllSubjects() {

        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 과목 전체 목록 조회 - User: {}", username);

        List<SubjectResponse> responses = subjectService.getAllSubjects(username);
        return ResponseEntity.ok(responses);
    }

    // 과목 수정
    @PutMapping("/subjects/{subject_id}")
    public ResponseEntity<SubjectResponse> updateSubject(
            @PathVariable("subject_id") Long id,
            @RequestBody SubjectRequest request
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 과목 수정 요청 - User: {}, SubjectID: {}, NewName: {}", username, id, request.name());

        SubjectResponse response = subjectService.updateSubject(username, id, request.name());

        return ResponseEntity.ok(response);
    }


    // 과목 삭제
    @DeleteMapping("/subjects/{subject_id}")
    public ResponseEntity<SubjectDeleteResponse> deleteSubject(@PathVariable("subject_id") Long id) {

        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Admin] 과목 삭제 요청 - User: {}, SubjectID: {}", username, id);

        SubjectDeleteResponse response = subjectService.deleteSubject(username, id);

        return ResponseEntity.ok(response);
    }
}
