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

@RestController
@RequestMapping("/api/classrooms")
@RequiredArgsConstructor
public class ClassroomController {

    private final ClassroomUseCase classroomUseCase;

    @PostMapping
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    @Audited(action = "CLASSROOM_CREATE", targetType = "CLASSROOM", target = "#result.classroomId")
    public ResponseEntity<CreateClassroomResponse> create(
            @CurrentUser LoginUser user, @Valid @RequestBody CreateClassroomRequest request) {
        CreateClassroomResult result = classroomUseCase.create(request.toCommand(user.academyId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(CreateClassroomResponse.from(result));
    }

    @GetMapping
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    public ResponseEntity<ClassroomListResponse> findAll(@CurrentUser LoginUser user) {
        return ResponseEntity.ok(ClassroomListResponse.from(classroomUseCase.findAll(user.academyId())));
    }

    @GetMapping("/{classroomId}")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    public ResponseEntity<ClassroomDetailResponse> get(
            @CurrentUser LoginUser user, @PathVariable Long classroomId) {
        return ResponseEntity.ok(ClassroomDetailResponse.from(
                classroomUseCase.get(user.academyId(), classroomId)));
    }
}
