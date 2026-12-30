package deachanPJ.deachan.domain.classroom.presentation.api;

import deachanPJ.deachan.domain.classroom.application.usecase.TemplateVersionUseCase;
import deachanPJ.deachan.domain.classroom.presentation.api.response.TemplateLayoutResponse;
import deachanPJ.deachan.global.security.CurrentUser;
import deachanPJ.deachan.global.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/template-versions")
@RequiredArgsConstructor
public class TemplateVersionController {

    // 버전은 저장 후 바뀌지 않으므로 브라우저가 하루 동안 재사용
    private static final String ONE_DAY_CACHE = "private, max-age=86400";

    private final TemplateVersionUseCase templateVersionUseCase;

    @GetMapping("/{templateVersionId}/layout")
    @PreAuthorize("hasAnyRole('ACADEMY_ADMIN', 'STUDENT')")
    public ResponseEntity<TemplateLayoutResponse> getLayout(
            @CurrentUser LoginUser user, @PathVariable Long templateVersionId) {
        TemplateLayoutResponse response = TemplateLayoutResponse.from(
                templateVersionUseCase.getLayout(user.academyId(), templateVersionId));
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, ONE_DAY_CACHE).body(response);
    }
}
