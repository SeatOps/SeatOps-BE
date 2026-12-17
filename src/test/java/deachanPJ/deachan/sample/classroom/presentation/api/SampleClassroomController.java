package deachanPJ.deachan.sample.classroom.presentation.api;

import deachanPJ.deachan.global.audit.Audited;
import deachanPJ.deachan.global.security.CurrentUser;
import deachanPJ.deachan.global.security.LoginUser;
import deachanPJ.deachan.sample.classroom.application.usecase.SampleClassroomUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sample-classrooms")
public class SampleClassroomController {

    private final SampleClassroomUseCase classroomUseCase;

    public SampleClassroomController(SampleClassroomUseCase classroomUseCase) {
        this.classroomUseCase = classroomUseCase;
    }

    @GetMapping("/{classroomId}")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    public SampleClassroomResponse get(@CurrentUser LoginUser user, @PathVariable Long classroomId) {
        return SampleClassroomResponse.from(classroomUseCase.get(user.academyId(), classroomId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "SAMPLE_CLASSROOM_CREATE", targetType = "SAMPLE_CLASSROOM", target = "#result.id")
    public ResponseEntity<SampleClassroomResponse> create(
            @CurrentUser LoginUser user, @Valid @RequestBody SampleClassroomRequest request) {
        SampleClassroomResponse response =
                SampleClassroomResponse.from(classroomUseCase.create(user.academyId(), request.name()));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{classroomId}")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "SAMPLE_CLASSROOM_RENAME", targetType = "SAMPLE_CLASSROOM", target = "#classroomId")
    public SampleClassroomResponse rename(
            @CurrentUser LoginUser user, @PathVariable Long classroomId,
            @Valid @RequestBody SampleClassroomRequest request) {
        return SampleClassroomResponse.from(
                classroomUseCase.rename(user.academyId(), classroomId, request.name()));
    }

    /** 일부러 틀린 예: target 이름이 파라미터와 달라 기록에 실패한다. 업무 변경까지 취소되는지 확인할 때 쓴다. */
    @PostMapping("/broken-audit")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "SAMPLE_CLASSROOM_CREATE", targetType = "SAMPLE_CLASSROOM", target = "#clasroomId")
    public SampleClassroomResponse createWithBrokenAudit(
            @CurrentUser LoginUser user, @Valid @RequestBody SampleClassroomRequest request) {
        return SampleClassroomResponse.from(classroomUseCase.create(user.academyId(), request.name()));
    }
}
