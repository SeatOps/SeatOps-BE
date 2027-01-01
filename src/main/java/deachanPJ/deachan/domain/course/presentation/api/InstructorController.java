package deachanPJ.deachan.domain.course.presentation.api;

import deachanPJ.deachan.domain.course.application.usecase.InstructorUseCase;
import deachanPJ.deachan.domain.course.presentation.api.request.InstructorRequest;
import deachanPJ.deachan.domain.course.presentation.api.response.InstructorListResponse;
import deachanPJ.deachan.domain.course.presentation.api.response.InstructorResponse;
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

@Tag(name = "강사")
@RestController
@RequestMapping("/api/instructors")
@RequiredArgsConstructor
public class InstructorController {

    private final InstructorUseCase instructorUseCase;

    @Operation(summary = "강사 등록 (ADM-21)")
    @ApiResponse(responseCode = "201", description = "등록됨")
    @ApiResponse(responseCode = "409", description = "INSTRUCTOR_NAME_DUPLICATED")
    @PostMapping
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "INSTRUCTOR_CREATE", targetType = "INSTRUCTOR", target = "#result.instructorId")
    public ResponseEntity<InstructorResponse> register(
            @CurrentUser LoginUser user, @Valid @RequestBody InstructorRequest request) {
        InstructorResponse response = InstructorResponse.from(
                instructorUseCase.register(user.academyId(), request.name()));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "강사 목록 조회 (ADM-22)", description = "삭제되지 않은 강사, 이름순")
    @GetMapping
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    public ResponseEntity<InstructorListResponse> findAll(@CurrentUser LoginUser user) {
        return ResponseEntity.ok(InstructorListResponse.from(instructorUseCase.findAll(user.academyId())));
    }

    @Operation(summary = "강사 이름 수정 (ADM-22)")
    @ApiResponse(responseCode = "200", description = "수정됨")
    @ApiResponse(responseCode = "404", description = "INSTRUCTOR_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "INSTRUCTOR_NAME_DUPLICATED")
    @PatchMapping("/{instructorId}")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "INSTRUCTOR_UPDATE", targetType = "INSTRUCTOR", target = "#instructorId")
    public ResponseEntity<InstructorResponse> rename(
            @CurrentUser LoginUser user, @PathVariable Long instructorId, @Valid @RequestBody InstructorRequest request) {
        return ResponseEntity.ok(InstructorResponse.from(
                instructorUseCase.rename(user.academyId(), instructorId, request.name())));
    }

    @Operation(summary = "강사 삭제 (ADM-22)", description = "삭제되지 않은 수업명이 쓰지 않는 강사만 지운다")
    @ApiResponse(responseCode = "204", description = "삭제됨")
    @ApiResponse(responseCode = "404", description = "INSTRUCTOR_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "INSTRUCTOR_IN_USE")
    @DeleteMapping("/{instructorId}")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "INSTRUCTOR_DELETE", targetType = "INSTRUCTOR", target = "#instructorId")
    public ResponseEntity<Void> delete(@CurrentUser LoginUser user, @PathVariable Long instructorId) {
        instructorUseCase.delete(user.academyId(), instructorId);
        return ResponseEntity.noContent().build();
    }
}
