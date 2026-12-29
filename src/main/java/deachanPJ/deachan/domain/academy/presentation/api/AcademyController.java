package deachanPJ.deachan.domain.academy.presentation.api;

import deachanPJ.deachan.domain.academy.application.usecase.AcademyUseCase;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySort;
import deachanPJ.deachan.domain.academy.presentation.api.request.CreateAcademyRequest;
import deachanPJ.deachan.domain.academy.presentation.api.response.AcademyListResponse;
import deachanPJ.deachan.domain.academy.presentation.api.response.AcademyResponse;
import deachanPJ.deachan.global.audit.Audited;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/internal/academies")
@RequiredArgsConstructor
public class AcademyController {

    private final AcademyUseCase academyUseCase;

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Audited(action = "ACADEMY_CREATE", targetType = "ACADEMY", target = "#result.academyId")
    public ResponseEntity<AcademyResponse> register(@Valid @RequestBody CreateAcademyRequest request) {
        Academy academy = academyUseCase.register(request.name());
        return ResponseEntity.status(HttpStatus.CREATED).body(AcademyResponse.from(academy));
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<AcademyListResponse> findAll(
            @RequestParam(defaultValue = "LATEST")AcademySort sort) {
        return ResponseEntity.ok(AcademyListResponse.from(academyUseCase.findAll(sort)));
    }
}
