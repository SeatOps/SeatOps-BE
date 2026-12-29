package deachanPJ.deachan.domain.academy.presentation.api;

import deachanPJ.deachan.domain.academy.application.usecase.AcademyUseCase;
import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AcademyController.class)
class AcademyControllerTest extends WebMvcTestSupport {

    @MockitoBean
    AcademyUseCase academyUseCase;

    @Test
    @DisplayName("슈퍼어드민이 학원을 등록하면 201과 학원 정보를 받는다")
    void register_201() throws Exception {
        givenRegistered("시대원 영통");

        register(tokens.superAdmin(1), "시대원 영통")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.academyId").value(1))
                .andExpect(jsonPath("$.name").value("시대원 영통"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("이름의 앞뒤 공백은 제거하고 넘긴다")
    void register_stripsName() throws Exception {
        givenRegistered("시대원 영통");

        register(tokens.superAdmin(1), "  시대원 영통  ")
                .andExpect(status().isCreated());

        verify(academyUseCase).register("시대원 영통");
    }

    @Test
    @DisplayName("공백을 빼고 50자면 등록된다")
    void register_52charsWithSpaces_201() throws Exception {
        String name = "가".repeat(50);
        givenRegistered(name);

        register(tokens.superAdmin(1), " " + name + " ")
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("이름이 공백뿐이면 400이다")
    void register_blankName_400() throws Exception {
        register(tokens.superAdmin(1), "   ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verifyNoInteractions(academyUseCase);
    }

    @Test
    @DisplayName("이름이 51자면 400이다")
    void register_51chars_400() throws Exception {
        register(tokens.superAdmin(1), "가".repeat(51))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verifyNoInteractions(academyUseCase);
    }

    @Test
    @DisplayName("이름이 중복이면 409다")
    void register_duplicated_409() throws Exception {
        given(academyUseCase.register("시대원 영통"))
                .willThrow(new ConflictException(AcademyErrorCode.ACADEMY_NAME_DUPLICATED));

        register(tokens.superAdmin(1), "시대원 영통")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACADEMY_NAME_DUPLICATED"))
                .andExpect(jsonPath("$.message").value("이미 등록된 학원입니다"));
    }

    @Test
    @DisplayName("학원 관리자, 학생, 학원 전환 토큰은 403이다")
    void register_forbidden_403() throws Exception {
        for (String token : new String[]{
                tokens.academyAdmin(71, 7), tokens.student(72, 7), tokens.switchedSuperAdmin(1, 7)}) {
            register(token, "시대원 영통").andExpect(status().isForbidden());
        }

        verifyNoInteractions(academyUseCase);
    }

    private void givenRegistered(String name) {
        given(academyUseCase.register(name)).willReturn(new Academy(1L, name, AcademyStatus.ACTIVE));
    }

    private ResultActions register(String token, String name) throws Exception {
        return mockMvc.perform(post("/api/internal/academies")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}"));
    }
}
