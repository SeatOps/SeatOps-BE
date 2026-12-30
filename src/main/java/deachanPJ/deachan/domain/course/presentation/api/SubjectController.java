package deachanPJ.deachan.domain.course.presentation.api;

import deachanPJ.deachan.domain.course.application.usecase.SubjectUseCase;
import deachanPJ.deachan.domain.course.presentation.api.request.SubjectRequest;
import deachanPJ.deachan.domain.course.presentation.api.response.SubjectListResponse;
import deachanPJ.deachan.domain.course.presentation.api.response.SubjectResponse;
import deachanPJ.deachan.global.audit.Audited;
import deachanPJ.deachan.global.security.CurrentUser;
import deachanPJ.deachan.global.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "과목")
@RestController
@RequestMapping("/api/subjects")
@RequiredArgsConstructor
public class SubjectController {

    private final SubjectUseCase subjectUseCase;

    @Operation(summary = "과목 등록 (ADM-14)")
    @ApiResponse(responseCode = "201", description = "등록됨")
    @ApiResponse(responseCode = "409", description = "SUBJECT_NAME_DUPLICATED")
    @PostMapping
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "SUBJECT_CREATE", targetType = "SUBJECT", target = "#result.subjectId")
    public ResponseEntity<SubjectResponse> register(
            @CurrentUser LoginUser user, @Valid @RequestBody SubjectRequest request) {
        SubjectResponse response = SubjectResponse.from(subjectUseCase.register(user.academyId(), request.name()));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "과목 목록 조회 (STU-09, ADM-15)", description = "삭제되지 않은 과목, 이름순")
    @GetMapping
    @PreAuthorize("hasAnyRole('ACADEMY_ADMIN', 'STUDENT')")
    public ResponseEntity<SubjectListResponse> findAll(@CurrentUser LoginUser user) {
        return ResponseEntity.ok(SubjectListResponse.from(subjectUseCase.findAll(user.academyId())));
    }

    @Operation(summary = "과목 이름 수정 (ADM-15)")
    @ApiResponse(responseCode = "200", description = "수정됨")
    @ApiResponse(responseCode = "404", description = "SUBJECT_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "SUBJECT_NAME_DUPLICATED (지금 이름 그대로여도 409)")
    @PatchMapping("/{subjectId}")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "SUBJECT_UPDATE", targetType = "SUBJECT", target = "#subjectId")
    public ResponseEntity<SubjectResponse> rename(
            @CurrentUser LoginUser user, @PathVariable Long subjectId, @Valid @RequestBody SubjectRequest request) {
        return ResponseEntity.ok(SubjectResponse.from(
                subjectUseCase.rename(user.academyId(), subjectId, request.name())));
    }

    @Operation(summary = "과목 삭제 (ADM-16)", description = "삭제되지 않은 수업명이 없는 과목만 지운다")
    @ApiResponse(responseCode = "204", description = "삭제됨")
    @ApiResponse(responseCode = "404", description = "SUBJECT_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "SUBJECT_HAS_COURSES")
    @DeleteMapping("/{subjectId}")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "SUBJECT_DELETE", targetType = "SUBJECT", target = "#subjectId")
    public ResponseEntity<Void> delete(@CurrentUser LoginUser user, @PathVariable Long subjectId) {
        subjectUseCase.delete(user.academyId(), subjectId);
        return ResponseEntity.noContent().build();
    }
}
