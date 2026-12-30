package deachanPJ.deachan.domain.course.presentation.api;

import deachanPJ.deachan.domain.course.application.usecase.InstructorUseCase;
import deachanPJ.deachan.domain.course.domain.exception.InstructorErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InstructorController.class)
class InstructorControllerTest extends WebMvcTestSupport {

    static final long ACADEMY_ID = 7L;

    @MockitoBean
    InstructorUseCase instructorUseCase;

    @Test
    @DisplayName("관리자가 강사를 등록하면 201과 instructorId·name을 받는다")
    void register_201() throws Exception {
        given(instructorUseCase.register(ACADEMY_ID, "신영균")).willReturn(new Instructor(3L, ACADEMY_ID, "신영균"));

        register(tokens.academyAdmin(71, ACADEMY_ID), "  신영균  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.instructorId").value(3))
                .andExpect(jsonPath("$.name").value("신영균"))
                .andExpect(jsonPath("$.academyId").doesNotExist());

        verify(instructorUseCase).register(ACADEMY_ID, "신영균");
    }

    @Test
    @DisplayName("학원을 전환한 슈퍼어드민은 전환한 학원으로 등록한다")
    void register_switchedSuperAdmin_201() throws Exception {
        given(instructorUseCase.register(ACADEMY_ID, "신영균")).willReturn(new Instructor(3L, ACADEMY_ID, "신영균"));

        register(tokens.switchedSuperAdmin(1, ACADEMY_ID), "신영균").andExpect(status().isCreated());

        verify(instructorUseCase).register(ACADEMY_ID, "신영균");
    }

    @Test
    @DisplayName("이름이 없거나 공백뿐이거나 31자면 400이다")
    void register_invalidName_400() throws Exception {
        for (String body : new String[]{"{}", "{\"name\":\"   \"}", "{\"name\":\"" + "가".repeat(31) + "\"}"}) {
            mockMvc.perform(post("/api/instructors")
                            .header("Authorization", bearer(tokens.academyAdmin(71, ACADEMY_ID)))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        verifyNoInteractions(instructorUseCase);
    }

    @Test
    @DisplayName("공백을 빼고 30자면 등록된다")
    void register_30chars_201() throws Exception {
        String name = "가".repeat(30);
        given(instructorUseCase.register(ACADEMY_ID, name)).willReturn(new Instructor(3L, ACADEMY_ID, name));

        register(tokens.academyAdmin(71, ACADEMY_ID), " " + name + " ").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("이름이 겹치면 409 INSTRUCTOR_NAME_DUPLICATED다")
    void register_duplicated_409() throws Exception {
        given(instructorUseCase.register(ACADEMY_ID, "신영균"))
                .willThrow(new ConflictException(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED));

        register(tokens.academyAdmin(71, ACADEMY_ID), "신영균")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSTRUCTOR_NAME_DUPLICATED"))
                .andExpect(jsonPath("$.message").value("이미 등록된 강사입니다"));
    }

    @Test
    @DisplayName("관리자는 강사 목록을 받는다")
    void findAll_200() throws Exception {
        given(instructorUseCase.findAll(ACADEMY_ID)).willReturn(List.of(new InstructorSummary(3L, "신영균", 2)));

        mockMvc.perform(get("/api/instructors").header("Authorization", bearer(tokens.academyAdmin(71, ACADEMY_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instructors[0].instructorId").value(3))
                .andExpect(jsonPath("$.instructors[0].name").value("신영균"))
                .andExpect(jsonPath("$.instructors[0].courseCount").value(2));
    }

    @Test
    @DisplayName("강사가 없으면 빈 목록이다")
    void findAll_empty_200() throws Exception {
        given(instructorUseCase.findAll(ACADEMY_ID)).willReturn(List.of());

        mockMvc.perform(get("/api/instructors").header("Authorization", bearer(tokens.academyAdmin(71, ACADEMY_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instructors").isEmpty());
    }

    @Test
    @DisplayName("학생과 전환하지 않은 슈퍼어드민은 등록·목록이 403이다")
    void forbidden_403() throws Exception {
        for (String token : new String[]{tokens.student(72, ACADEMY_ID), tokens.superAdmin(1)}) {
            register(token, "신영균").andExpect(status().isForbidden());
            mockMvc.perform(get("/api/instructors").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(instructorUseCase);
    }

    @Test
    @DisplayName("로그인하지 않으면 401이다")
    void unauthenticated_401() throws Exception {
        mockMvc.perform(get("/api/instructors")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/instructors").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"신영균\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(instructorUseCase);
    }

    private ResultActions register(String token, String name) throws Exception {
        return mockMvc.perform(post("/api/instructors")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}"));
    }
}
