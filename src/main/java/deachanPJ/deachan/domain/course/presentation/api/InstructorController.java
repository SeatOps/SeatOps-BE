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
}
