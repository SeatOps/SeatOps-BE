package deachanPJ.deachan.domain.classroom.presentation.api;

import deachanPJ.deachan.domain.classroom.application.usecase.TemplateVersionUseCase;
import deachanPJ.deachan.domain.classroom.presentation.api.response.TemplateLayoutResponse;
import deachanPJ.deachan.global.security.CurrentUser;
import deachanPJ.deachan.global.security.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "좌석 배치")
@RestController
@RequestMapping("/api/template-versions")
@RequiredArgsConstructor
public class TemplateVersionController {

    // 버전은 저장 후 바뀌지 않으므로 브라우저가 하루 동안 재사용
    private static final String ONE_DAY_CACHE = "private, max-age=86400";

    private final TemplateVersionUseCase templateVersionUseCase;

    @Operation(summary = "좌석 배치 조회 (STU-10, STU-12, ADM-04, ADM-08)")
    @ApiResponse(responseCode = "200", description = "조회됨")
    @ApiResponse(responseCode = "404", description = "LAYOUT_NOT_FOUND")
    @GetMapping("/{templateVersionId}/layout")
    @PreAuthorize("hasAnyRole('ACADEMY_ADMIN', 'STUDENT')")
    public ResponseEntity<TemplateLayoutResponse> getLayout(
            @CurrentUser LoginUser user, @PathVariable Long templateVersionId) {
        TemplateLayoutResponse response = TemplateLayoutResponse.from(
                templateVersionUseCase.getLayout(user.academyId(), templateVersionId));
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, ONE_DAY_CACHE).body(response);
    }
}
