package deachanPJ.deachan.domain.course.presentation.api;

import deachanPJ.deachan.domain.course.application.usecase.SubjectUseCase;
import deachanPJ.deachan.domain.course.domain.exception.SubjectErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Subject;
import deachanPJ.deachan.domain.course.domain.model.SubjectSummary;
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

@WebMvcTest(SubjectController.class)
class SubjectControllerTest extends WebMvcTestSupport {

    static final long ACADEMY_ID = 7L;

    @MockitoBean
    SubjectUseCase subjectUseCase;

    @Test
    @DisplayName("관리자가 과목을 등록하면 201과 subjectId·name을 받는다")
    void register_201() throws Exception {
        given(subjectUseCase.register(ACADEMY_ID, "국어")).willReturn(new Subject(1L, ACADEMY_ID, "국어"));

        send(post("/api/subjects"), tokens.academyAdmin(71, ACADEMY_ID), "  국어  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subjectId").value(1))
                .andExpect(jsonPath("$.name").value("국어"))
                .andExpect(jsonPath("$.academyId").doesNotExist());

        verify(subjectUseCase).register(ACADEMY_ID, "국어");
    }

    @Test
    @DisplayName("학원을 전환한 슈퍼어드민은 전환한 학원으로 등록한다")
    void register_switchedSuperAdmin_201() throws Exception {
        given(subjectUseCase.register(ACADEMY_ID, "국어")).willReturn(new Subject(1L, ACADEMY_ID, "국어"));

        send(post("/api/subjects"), tokens.switchedSuperAdmin(1, ACADEMY_ID), "국어")
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("이름이 공백뿐이거나 31자면 400이다")
    void register_invalidName_400() throws Exception {
        for (String name : new String[]{"   ", "가".repeat(31)}) {
            send(post("/api/subjects"), tokens.academyAdmin(71, ACADEMY_ID), name)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        verifyNoInteractions(subjectUseCase);
    }

    @Test
    @DisplayName("공백을 빼고 30자면 등록된다")
    void register_30chars_201() throws Exception {
        String name = "가".repeat(30);
        given(subjectUseCase.register(ACADEMY_ID, name)).willReturn(new Subject(1L, ACADEMY_ID, name));

        send(post("/api/subjects"), tokens.academyAdmin(71, ACADEMY_ID), " " + name + " ")
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("이름이 겹치면 409 SUBJECT_NAME_DUPLICATED다")
    void register_duplicated_409() throws Exception {
        given(subjectUseCase.register(ACADEMY_ID, "국어"))
                .willThrow(new ConflictException(SubjectErrorCode.SUBJECT_NAME_DUPLICATED));

        send(post("/api/subjects"), tokens.academyAdmin(71, ACADEMY_ID), "국어")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SUBJECT_NAME_DUPLICATED"))
                .andExpect(jsonPath("$.message").value("이미 있는 과목입니다"));
    }

    @Test
    @DisplayName("관리자와 학생은 과목 목록을 받는다")
    void findAll_200() throws Exception {
        given(subjectUseCase.findAll(ACADEMY_ID)).willReturn(List.of(new SubjectSummary(1L, "국어", 3)));

        for (String token : new String[]{tokens.academyAdmin(71, ACADEMY_ID), tokens.student(72, ACADEMY_ID)}) {
            mockMvc.perform(get("/api/subjects").header("Authorization", bearer(token)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.subjects[0].subjectId").value(1))
                    .andExpect(jsonPath("$.subjects[0].name").value("국어"))
                    .andExpect(jsonPath("$.subjects[0].courseCount").value(3));
        }
    }

    @Test
    @DisplayName("과목 이름을 바꾸면 200과 바뀐 과목을 받는다")
    void rename_200() throws Exception {
        given(subjectUseCase.rename(ACADEMY_ID, 1L, "문학")).willReturn(new Subject(1L, ACADEMY_ID, "문학"));

        send(patch("/api/subjects/1"), tokens.academyAdmin(71, ACADEMY_ID), "문학")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subjectId").value(1))
                .andExpect(jsonPath("$.name").value("문학"));
    }

    @Test
    @DisplayName("지금 이름 그대로 수정하면 409와 '중복된 이름으로 변경할 수 없습니다'를 받는다")
    void rename_sameName_409() throws Exception {
        given(subjectUseCase.rename(ACADEMY_ID, 1L, "국어")).willThrow(new ConflictException(
                SubjectErrorCode.SUBJECT_NAME_DUPLICATED, SubjectErrorCode.SAME_NAME_MESSAGE, Map.of()));

        send(patch("/api/subjects/1"), tokens.academyAdmin(71, ACADEMY_ID), "국어")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SUBJECT_NAME_DUPLICATED"))
                .andExpect(jsonPath("$.message").value("중복된 이름으로 변경할 수 없습니다"));
    }

    @Test
    @DisplayName("없는 과목을 수정하면 404 SUBJECT_NOT_FOUND다")
    void rename_notFound_404() throws Exception {
        given(subjectUseCase.rename(ACADEMY_ID, 99L, "문학"))
                .willThrow(new NotFoundException(SubjectErrorCode.SUBJECT_NOT_FOUND));

        send(patch("/api/subjects/99"), tokens.academyAdmin(71, ACADEMY_ID), "문학")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SUBJECT_NOT_FOUND"));
    }

    @Test
    @DisplayName("과목을 삭제하면 204이고 본문이 없다")
    void delete_204() throws Exception {
        mockMvc.perform(delete("/api/subjects/1").header("Authorization", bearer(tokens.academyAdmin(71, ACADEMY_ID))))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(subjectUseCase).delete(ACADEMY_ID, 1L);
    }

    @Test
    @DisplayName("수업명이 남은 과목을 삭제하면 409 SUBJECT_HAS_COURSES와 개수가 든 문구를 받는다")
    void delete_hasCourses_409() throws Exception {
        willThrow(new ConflictException(SubjectErrorCode.SUBJECT_HAS_COURSES,
                SubjectErrorCode.hasCoursesMessage(2), Map.of()))
                .given(subjectUseCase).delete(ACADEMY_ID, 1L);

        mockMvc.perform(delete("/api/subjects/1").header("Authorization", bearer(tokens.academyAdmin(71, ACADEMY_ID))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SUBJECT_HAS_COURSES"))
                .andExpect(jsonPath("$.message")
                        .value("이 과목에 수업명 2개가 있습니다. 수업명을 먼저 삭제하거나 다른 과목으로 옮겨주세요"));
    }

    @Test
    @DisplayName("학생과 전환하지 않은 슈퍼어드민은 등록·수정·삭제가 403이다")
    void write_forbidden_403() throws Exception {
        for (String token : new String[]{tokens.student(72, ACADEMY_ID), tokens.superAdmin(1)}) {
            send(post("/api/subjects"), token, "국어").andExpect(status().isForbidden());
            send(patch("/api/subjects/1"), token, "국어").andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/subjects/1").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(subjectUseCase);
    }

    @Test
    @DisplayName("전환하지 않은 슈퍼어드민은 목록도 403이다")
    void findAll_superAdmin_403() throws Exception {
        mockMvc.perform(get("/api/subjects").header("Authorization", bearer(tokens.superAdmin(1))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(subjectUseCase);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String name) throws Exception {
        return mockMvc.perform(request
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}"));
    }
}
