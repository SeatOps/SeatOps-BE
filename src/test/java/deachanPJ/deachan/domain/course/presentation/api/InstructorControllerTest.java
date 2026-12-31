package deachanPJ.deachan.domain.course.presentation.api;

import deachanPJ.deachan.domain.course.application.usecase.InstructorUseCase;
import deachanPJ.deachan.domain.course.domain.exception.InstructorErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
    @DisplayName("관리자가 이름을 바꾸면 200과 바뀐 이름을 받는다")
    void rename_200() throws Exception {
        given(instructorUseCase.rename(ACADEMY_ID, 3L, "김철수")).willReturn(new Instructor(3L, ACADEMY_ID, "김철수"));

        send(patch("/api/instructors/3"), tokens.academyAdmin(71, ACADEMY_ID), " 김철수 ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instructorId").value(3))
                .andExpect(jsonPath("$.name").value("김철수"));

        verify(instructorUseCase).rename(ACADEMY_ID, 3L, "김철수");
    }

    @Test
    @DisplayName("수정할 이름이 공백뿐이거나 31자면 400이다")
    void rename_invalidName_400() throws Exception {
        for (String name : new String[]{"   ", "가".repeat(31)}) {
            send(patch("/api/instructors/3"), tokens.academyAdmin(71, ACADEMY_ID), name)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        verifyNoInteractions(instructorUseCase);
    }

    @Test
    @DisplayName("없는 강사를 고치면 404 INSTRUCTOR_NOT_FOUND다")
    void rename_notFound_404() throws Exception {
        given(instructorUseCase.rename(ACADEMY_ID, 99L, "김철수"))
                .willThrow(new NotFoundException(InstructorErrorCode.INSTRUCTOR_NOT_FOUND));

        send(patch("/api/instructors/99"), tokens.academyAdmin(71, ACADEMY_ID), "김철수")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INSTRUCTOR_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("강사를 찾을 수 없습니다"));
    }

    @Test
    @DisplayName("지금 이름 그대로 고치면 409와 '중복된 이름으로 변경할 수 없습니다'다")
    void rename_sameName_409() throws Exception {
        given(instructorUseCase.rename(ACADEMY_ID, 3L, "신영균"))
                .willThrow(new ConflictException(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED,
                        InstructorErrorCode.SAME_NAME_MESSAGE, Map.of()));

        send(patch("/api/instructors/3"), tokens.academyAdmin(71, ACADEMY_ID), "신영균")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSTRUCTOR_NAME_DUPLICATED"))
                .andExpect(jsonPath("$.message").value("중복된 이름으로 변경할 수 없습니다"));
    }

    @Test
    @DisplayName("관리자가 강사를 지우면 204이고 본문이 없다")
    void delete_204() throws Exception {
        mockMvc.perform(delete("/api/instructors/3").header("Authorization", bearer(tokens.academyAdmin(71, ACADEMY_ID))))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(instructorUseCase).delete(ACADEMY_ID, 3L);
    }

    @Test
    @DisplayName("쓰는 수업명이 있으면 409 INSTRUCTOR_IN_USE와 수업명 수 문구다")
    void delete_inUse_409() throws Exception {
        willThrow(new ConflictException(InstructorErrorCode.INSTRUCTOR_IN_USE,
                InstructorErrorCode.inUseMessage(2), Map.of()))
                .given(instructorUseCase).delete(ACADEMY_ID, 3L);

        mockMvc.perform(delete("/api/instructors/3").header("Authorization", bearer(tokens.academyAdmin(71, ACADEMY_ID))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSTRUCTOR_IN_USE"))
                .andExpect(jsonPath("$.message")
                        .value("이 강사를 쓰는 수업명 2개가 있습니다. 수업명의 강사를 먼저 바꿔 주세요"));
    }

    @Test
    @DisplayName("없는 강사를 지우면 404 INSTRUCTOR_NOT_FOUND다")
    void delete_notFound_404() throws Exception {
        willThrow(new NotFoundException(InstructorErrorCode.INSTRUCTOR_NOT_FOUND))
                .given(instructorUseCase).delete(ACADEMY_ID, 99L);

        mockMvc.perform(delete("/api/instructors/99").header("Authorization", bearer(tokens.academyAdmin(71, ACADEMY_ID))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INSTRUCTOR_NOT_FOUND"));
    }

    @Test
    @DisplayName("학원을 전환한 슈퍼어드민은 전환한 학원의 강사를 고치고 지운다")
    void write_switchedSuperAdmin() throws Exception {
        given(instructorUseCase.rename(ACADEMY_ID, 3L, "김철수")).willReturn(new Instructor(3L, ACADEMY_ID, "김철수"));
        String token = tokens.switchedSuperAdmin(1, ACADEMY_ID);

        send(patch("/api/instructors/3"), token, "김철수").andExpect(status().isOk());
        mockMvc.perform(delete("/api/instructors/3").header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        verify(instructorUseCase).delete(ACADEMY_ID, 3L);
    }

    @Test
    @DisplayName("학생과 전환하지 않은 슈퍼어드민은 등록·목록·수정·삭제가 403이다")
    void forbidden_403() throws Exception {
        for (String token : new String[]{tokens.student(72, ACADEMY_ID), tokens.superAdmin(1)}) {
            register(token, "신영균").andExpect(status().isForbidden());
            mockMvc.perform(get("/api/instructors").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
            send(patch("/api/instructors/3"), token, "김철수").andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/instructors/3").header("Authorization", bearer(token)))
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
        return send(post("/api/instructors"), token, name);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String name) throws Exception {
        return mockMvc.perform(request
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}"));
    }
}
