package deachanPJ.deachan.domain.academy.presentation.api;

import deachanPJ.deachan.domain.academy.application.usecase.AcademyUseCase;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySort;
import deachanPJ.deachan.domain.academy.presentation.api.request.CreateAcademyRequest;
import deachanPJ.deachan.domain.academy.presentation.api.response.AcademyListResponse;
import deachanPJ.deachan.domain.academy.presentation.api.response.AcademyResponse;
import deachanPJ.deachan.global.audit.Audited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "학원")
@RestController
@RequestMapping("/api/internal/academies")
@RequiredArgsConstructor
public class AcademyController {

    private final AcademyUseCase academyUseCase;

    @Operation(summary = "학원 등록 (SUP-01)")
    @ApiResponse(responseCode = "201", description = "등록됨")
    @ApiResponse(responseCode = "409", description = "ACADEMY_NAME_DUPLICATED")
    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Audited(action = "ACADEMY_CREATE", targetType = "ACADEMY", target = "#result.academyId")
    public ResponseEntity<AcademyResponse> register(@Valid @RequestBody CreateAcademyRequest request) {
        Academy academy = academyUseCase.register(request.name());
        return ResponseEntity.status(HttpStatus.CREATED).body(AcademyResponse.from(academy));
    }

    @Operation(summary = "학원 목록 조회 (SUP-01, SUP-02)")
    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<AcademyListResponse> findAll(
            @RequestParam(defaultValue = "LATEST")AcademySort sort) {
        return ResponseEntity.ok(AcademyListResponse.from(academyUseCase.findAll(sort)));
    }
}
