package deachanPJ.deachan.domain.classroom.presentation.api;

import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomUseCase;
import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomResult;
import deachanPJ.deachan.domain.classroom.presentation.api.request.CreateClassroomRequest;
import deachanPJ.deachan.domain.classroom.presentation.api.response.ClassroomDetailResponse;
import deachanPJ.deachan.domain.classroom.presentation.api.response.ClassroomListResponse;
import deachanPJ.deachan.domain.classroom.presentation.api.response.CreateClassroomResponse;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "강의실")
@RestController
@RequestMapping("/api/classrooms")
@RequiredArgsConstructor
public class ClassroomController {

    private final ClassroomUseCase classroomUseCase;

    @Operation(summary = "강의실·좌석 템플릿 생성 (ADM-11)")
    @ApiResponse(responseCode = "201", description = "생성됨")
    @ApiResponse(responseCode = "400", description = "INVALID_LAYOUT, SEAT_COUNT_OUT_OF_RANGE, DUPLICATE_SEAT_NUMBER, SEAT_MERGE_NOT_ALLOWED")
    @ApiResponse(responseCode = "409", description = "CLASSROOM_NAME_DUPLICATED")
    @PostMapping
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "CLASSROOM_CREATE", targetType = "CLASSROOM", target = "#result.classroomId")
    public ResponseEntity<CreateClassroomResponse> create(
            @CurrentUser LoginUser user, @Valid @RequestBody CreateClassroomRequest request) {
        CreateClassroomResult result = classroomUseCase.create(request.toCommand(user.academyId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(CreateClassroomResponse.from(result));
    }

    @Operation(summary = "강의실 목록 조회 (ADM-01, ADM-10, ADM-11)")
    @GetMapping
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    public ResponseEntity<ClassroomListResponse> findAll(@CurrentUser LoginUser user) {
        return ResponseEntity.ok(ClassroomListResponse.from(classroomUseCase.findAll(user.academyId())));
    }

    @Operation(summary = "강의실 상세 조회 (ADM-11, ADM-12)")
    @ApiResponse(responseCode = "200", description = "조회됨")
    @ApiResponse(responseCode = "404", description = "CLASSROOM_NOT_FOUND")
    @GetMapping("/{classroomId}")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    public ResponseEntity<ClassroomDetailResponse> get(
            @CurrentUser LoginUser user, @PathVariable Long classroomId) {
        return ResponseEntity.ok(ClassroomDetailResponse.from(
                classroomUseCase.get(user.academyId(), classroomId)));
    }
}
