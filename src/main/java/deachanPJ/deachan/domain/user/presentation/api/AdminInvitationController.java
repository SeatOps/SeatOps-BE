package deachanPJ.deachan.domain.user.presentation.api;

import deachanPJ.deachan.domain.user.application.usecase.AdminInvitationUseCase;
import deachanPJ.deachan.domain.user.application.usecase.InviteAdminResult;
import deachanPJ.deachan.domain.user.presentation.api.request.AcceptInvitationRequest;
import deachanPJ.deachan.domain.user.presentation.api.request.InviteAdminRequest;
import deachanPJ.deachan.domain.user.presentation.api.response.AcceptInvitationResponse;
import deachanPJ.deachan.domain.user.presentation.api.response.InviteAdminResponse;
import deachanPJ.deachan.global.audit.Audited;
import deachanPJ.deachan.global.security.PermitAllEndpoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "관리자 초대")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class AdminInvitationController {

    private final AdminInvitationUseCase adminInvitationUseCase;

    @Operation(summary = "관리자 초대 메일 발송 (SUP-02)")
    @ApiResponse(responseCode = "201", description = "초대됨")
    @ApiResponse(responseCode = "404", description = "ACADEMY_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "LOGIN_ID_DUPLICATED, EMAIL_DUPLICATED")
    @PostMapping("/internal/academies/{academyId}/admin-invitations")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Audited(action = "ADMIN_INVITE", targetType = "ADMIN_INVITATION", target = "#result.invitationId")
    public ResponseEntity<InviteAdminResponse> invite(
            @PathVariable Long academyId, @Valid @RequestBody InviteAdminRequest request) {
        InviteAdminResult result = adminInvitationUseCase.invite(request.toCommand(academyId));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(InviteAdminResponse.from(result));
    }

    @Operation(summary = "관리자 초대 수락 (SUP-02)")
    @ApiResponse(responseCode = "201", description = "계정 생성됨")
    @ApiResponse(responseCode = "400", description = "INVALID_INVITATION")
    @ApiResponse(responseCode = "409", description = "LOGIN_ID_DUPLICATED, EMAIL_DUPLICATED")
    @PostMapping("/admin-invitations/accept")
    @PermitAllEndpoint
    public ResponseEntity<AcceptInvitationResponse> accept(@Valid @RequestBody AcceptInvitationRequest request) {
        String username = adminInvitationUseCase.accept(request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(new AcceptInvitationResponse(username));
    }

}
