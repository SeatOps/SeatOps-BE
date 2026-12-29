package deachanPJ.deachan.domain.auth.presentation.api;

import deachanPJ.deachan.domain.auth.application.usecase.AcademySwitchUseCase;
import deachanPJ.deachan.domain.auth.presentation.api.response.AcademySwitchResponse;
import deachanPJ.deachan.global.audit.Audited;
import deachanPJ.deachan.global.security.CurrentUser;
import deachanPJ.deachan.global.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/internal/academies")
@RequiredArgsConstructor
public class AcademySwitchController {

    private final AcademySwitchUseCase academySwitchUseCase;

    /** 전환 토큰은 ACADEMY_ADMIN 역할만 가지므로 여기서 403이다. 다른 학원으로 옮길 때도 전환 전 토큰으로 부른다. */
    @PostMapping("/{academyId}/switch")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Audited(action = "ACADEMY_SWITCH", targetType = "ACADEMY", target = "#academyId")
    public ResponseEntity<AcademySwitchResponse> switchAcademy(
            @CurrentUser LoginUser user, @PathVariable Long academyId) {
        return ResponseEntity.ok(
                AcademySwitchResponse.from(academySwitchUseCase.switchTo(user.userId(), academyId)));
    }
}
