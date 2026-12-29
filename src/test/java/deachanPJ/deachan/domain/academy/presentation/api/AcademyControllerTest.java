package deachanPJ.deachan.domain.academy.presentation.api;

import deachanPJ.deachan.domain.academy.application.usecase.AcademyUseCase;
import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySort;
import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.domain.academy.domain.model.AcademySummary;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    @Test
    @DisplayName("목록은 학원 정보 5개 필드를 주고 sort가 없으면 최신순이다")
    void findAll_200() throws Exception {
        given(academyUseCase.findAll(AcademySort.LATEST)).willReturn(List.of(new AcademySummary(
                1L, "시대원 영통", AcademyStatus.ACTIVE, 2, LocalDateTime.of(2026, 12, 1, 9, 0, 0, 123_456_000))));

        list(tokens.superAdmin(1), "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.academies[0].academyId").value(1))
                .andExpect(jsonPath("$.academies[0].name").value("시대원 영통"))
                .andExpect(jsonPath("$.academies[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.academies[0].adminCount").value(2))
                .andExpect(jsonPath("$.academies[0].createdAt").value("2026-12-01T09:00:00"));
    }

    @Test
    @DisplayName("sort=NAME이면 이름순으로 조회하고, 결과가 없으면 빈 배열이다")
    void findAll_sortByName() throws Exception {
        given(academyUseCase.findAll(AcademySort.NAME)).willReturn(List.of());

        list(tokens.superAdmin(1), "?sort=NAME")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.academies").isEmpty());

        verify(academyUseCase).findAll(AcademySort.NAME);
    }

    @Test
    @DisplayName("정해지지 않은 sort는 400이다")
    void findAll_unknownSort_400() throws Exception {
        list(tokens.superAdmin(1), "?sort=SIZE")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verifyNoInteractions(academyUseCase);
    }

    @Test
    @DisplayName("목록도 학원 관리자, 학생, 학원 전환 토큰은 403이다")
    void findAll_forbidden_403() throws Exception {
        for (String token : new String[]{
                tokens.academyAdmin(71, 7), tokens.student(72, 7), tokens.switchedSuperAdmin(1, 7)}) {
            list(token, "").andExpect(status().isForbidden());
        }

        verifyNoInteractions(academyUseCase);
    }

    private ResultActions list(String token, String query) throws Exception {
        return mockMvc.perform(get("/api/internal/academies" + query).header("Authorization", bearer(token)));
    }
}
