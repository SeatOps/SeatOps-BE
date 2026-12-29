package deachanPJ.deachan.domain.user.presentation.api;

import deachanPJ.deachan.domain.user.application.usecase.AcceptInvitationCommand;
import deachanPJ.deachan.domain.user.application.usecase.AdminInvitationUseCase;
import deachanPJ.deachan.domain.user.application.usecase.InviteAdminCommand;
import deachanPJ.deachan.domain.user.application.usecase.InviteAdminResult;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminInvitationController.class)
class AdminInvitationControllerTest extends WebMvcTestSupport {

    @MockitoBean
    AdminInvitationUseCase useCase;

    @Test
    void invite_201_withResent() throws Exception {
        given(useCase.invite(new InviteAdminCommand(7L, "김원장", "ytadmin", "admin@example.com")))
                .willReturn(new InviteAdminResult(12L, LocalDateTime.of(2026, 12, 31, 10, 0), true));

        invite(tokens.superAdmin(1), "ytadmin")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invitationId").value(12))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-31T10:00:00"))
                .andExpect(jsonPath("$.resent").value(true));
    }

    @Test
    void invite_403_forAcademyAdmin() throws Exception {
        invite(tokens.academyAdmin(71, 7), "ytadmin").andExpect(status().isForbidden());

        verifyNoInteractions(useCase);
    }

    @Test
    void invite_400_badUsername() throws Exception {
        invite(tokens.superAdmin(1), "ab!")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verifyNoInteractions(useCase);
    }

    @Test
    void accept_201_withoutLogin() throws Exception {
        given(useCase.accept(new AcceptInvitationCommand("t", "abcd1234", null))).willReturn("ytadmin");

        accept("abcd1234")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("ytadmin"));
    }

    @Test
    void accept_400_weakPassword() throws Exception {
        accept("abcdefgh")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verifyNoInteractions(useCase);
    }

    private ResultActions invite(String token, String username) throws Exception {
        return mockMvc.perform(post("/api/internal/academies/7/admin-invitations")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"김원장\",\"username\":\"" + username + "\",\"email\":\"admin@example.com\"}"));
    }

    private ResultActions accept(String password) throws Exception {
        return mockMvc.perform(post("/api/admin-invitations/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"t\",\"password\":\"" + password + "\"}"));
    }
}
