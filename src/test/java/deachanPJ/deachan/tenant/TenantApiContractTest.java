package deachanPJ.deachan.tenant;

import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.global.security.AccountStatusRepository.AccountStatus;
import deachanPJ.deachan.sample.classroom.application.usecase.SampleClassroomUseCase;
import deachanPJ.deachan.sample.classroom.domain.exception.SampleClassroomErrorCode;
import deachanPJ.deachan.sample.classroom.domain.model.SampleClassroom;
import deachanPJ.deachan.sample.classroom.presentation.api.SampleClassroomController;
import deachanPJ.deachan.sample.classroom.presentation.api.SampleOpenController;
import deachanPJ.deachan.sample.classroom.presentation.api.SampleSuperAdminController;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 모든 도메인이 공유하는 API 계약: 인증·인가·실패 응답·쓰기 상태 재확인. */
@WebMvcTest({SampleClassroomController.class, SampleSuperAdminController.class, SampleOpenController.class})
@ExtendWith(OutputCaptureExtension.class)
class TenantApiContractTest extends WebMvcTestSupport {

    private static final String URL = "/api/sample-classrooms";

    @MockitoBean
    SampleClassroomUseCase classroomUseCase;

    @Test
    @DisplayName("토큰이 없으면 401이고 응답의 traceId는 응답 헤더·로그와 같다")
    void missingToken(CapturedOutput output) throws Exception {
        MvcResult result = mockMvc.perform(get(URL + "/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$", aMapWithSize(6)))
                .andExpect(jsonPath("$.timestamp", matchesPattern("\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d")))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다"))
                .andExpect(jsonPath("$.traceId", matchesPattern("[0-9a-f]{16}")))
                .andExpect(jsonPath("$.details", aMapWithSize(0)))
                .andReturn();

        String traceId = result.getResponse().getHeader("X-Trace-Id");
        assertThat(result.getResponse().getContentAsString()).contains(traceId);
        assertThat(output).contains(traceId)
                .contains("event=security_authentication_rejected reason=MISSING")
                .contains("event=http_request_completed status=401 durationMs=");
    }

    @Test
    @DisplayName("리프레시 토큰·만료 토큰·깨진 토큰을 Bearer로 쓰면 모두 같은 401이고 이유는 로그에만 남는다")
    void invalidTokens(CapturedOutput output) throws Exception {
        String refresh = tokens.sign(tokens.builder(Instant.now())
                .subject("71").claim("role", "ACADEMY_ADMIN").claim("academyId", 7).claim("typ", "refresh"));
        String expired = tokens.sign(tokens.builder(Instant.now().minusSeconds(7200))
                .subject("71").claim("role", "ACADEMY_ADMIN").claim("academyId", 7).claim("typ", "access"));

        for (String token : List.of(refresh, expired, "broken-token-value")) {
            request(get(URL + "/1"), token)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                    .andExpect(jsonPath("$.details", aMapWithSize(0)));
            assertThat(output).doesNotContain(token);
        }

        assertThat(output).contains("reason=WRONG_TYPE").contains("reason=EXPIRED").contains("reason=MALFORMED");
        verifyNoInteractions(classroomUseCase);
    }

    @Test
    @DisplayName("역할이 맞지 않으면 403이고 보안 이벤트로 남는다")
    void wrongRole(CapturedOutput output) throws Exception {
        request(get(URL + "/1"), tokens.student(72, 7))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.traceId", matchesPattern("[0-9a-f]{16}")));

        assertThat(output).contains("event=security_access_denied role=STUDENT")
                .contains("user=72 academy=7");
    }

    @Test
    @DisplayName("슈퍼어드민은 학원을 전환해야 관리자 API를 쓸 수 있고, 서비스에는 전환한 학원이 넘어간다")
    void superAdminNeedsSwitch() throws Exception {
        given(classroomUseCase.get(7L, 1L)).willReturn(new SampleClassroom(1L, 7L, "A"));

        request(get(URL + "/1"), tokens.superAdmin(1)).andExpect(status().isForbidden());
        request(get(URL + "/1"), tokens.switchedSuperAdmin(1, 7)).andExpect(status().isOk());

        verify(classroomUseCase).get(7L, 1L);
    }

    @Test
    @DisplayName("슈퍼어드민 전용 API는 전환하지 않은 슈퍼어드민만 쓸 수 있다")
    void superAdminOnlyApi() throws Exception {
        request(get("/api/sample-academies"), tokens.superAdmin(1)).andExpect(status().isOk());

        for (String token : List.of(
                tokens.switchedSuperAdmin(1, 7), tokens.academyAdmin(71, 7), tokens.student(72, 7))) {
            request(get("/api/sample-academies"), token)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
    }

    @Test
    @DisplayName("정지된 사용자·학원의 쓰기는 403, 탈퇴한 사용자의 쓰기는 401이고 서비스까지 가지 않는다")
    void suspendedWrites() throws Exception {
        given(accountStatusRepository.findStatus(71L, 7L)).willReturn(
                Optional.of(new AccountStatus(true, false)),
                Optional.of(new AccountStatus(false, true)),
                Optional.empty());

        rename(tokens.academyAdmin(71, 7)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_SUSPENDED"));
        rename(tokens.academyAdmin(71, 7)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACADEMY_SUSPENDED"));
        rename(tokens.academyAdmin(71, 7)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        verifyNoInteractions(classroomUseCase);
    }

    @Test
    @DisplayName("조회와 공개 API는 상태를 다시 확인하지 않는다")
    void readsAndPublicApisSkipStatusCheck() throws Exception {
        given(classroomUseCase.get(7L, 1L)).willReturn(new SampleClassroom(1L, 7L, "A"));

        request(get(URL + "/1"), tokens.academyAdmin(71, 7)).andExpect(status().isOk());
        request(post("/api/auth/sample-open"), tokens.academyAdmin(71, 7)).andExpect(status().isOk());
        request(post("/api/auth/sample-open"), "broken-token-value").andExpect(status().isOk());

        verify(accountStatusRepository, never()).findStatus(any(), any());
    }

    @Test
    @DisplayName("입력값 오류는 400이고 details.errors에 틀린 항목을 모두 담는다")
    void invalidInput() throws Exception {
        String admin = tokens.academyAdmin(71, 7);

        request(json(post(URL), "{\"name\":\" \",\"capacity\":0}"), admin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.details.errors.length()").value(2))
                .andExpect(jsonPath("$.details.errors[?(@.field=='name')].reason").value("강의실 이름을 입력해 주세요"))
                .andExpect(jsonPath("$.details.errors[?(@.field=='capacity')].reason").value("1 이상이어야 합니다"));
        request(json(post(URL), "{\"name\":\"A\",\"capacity\":\"many\"}"), admin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.errors[0].field").value("capacity"))
                .andExpect(jsonPath("$.details.errors[0].reason").value("형식이 올바르지 않습니다"));
        request(json(post(URL), "{깨진 JSON"), admin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.errors.length()").value(0));
        request(get(URL + "/abc"), admin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.errors[0].field").value("classroomId"));
    }

    @Test
    @DisplayName("도메인 예외는 ErrorCode의 상태·코드로 나가고, 바꾼 문구와 details도 그대로 담는다")
    void domainExceptions() throws Exception {
        String admin = tokens.academyAdmin(71, 7);
        given(classroomUseCase.get(7L, 1L))
                .willThrow(new NotFoundException(SampleClassroomErrorCode.SAMPLE_CLASSROOM_NOT_FOUND))
                .willThrow(new ConflictException(SampleClassroomErrorCode.SAMPLE_CLASSROOM_IN_USE,
                        "진행 예정인 수업 2개가 이 강의실을 사용 중입니다", Map.of("sessions", List.of(301, 302))));

        request(get(URL + "/1"), admin).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SAMPLE_CLASSROOM_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("강의실을 찾을 수 없습니다"));
        request(get(URL + "/1"), admin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SAMPLE_CLASSROOM_IN_USE"))
                .andExpect(jsonPath("$.message").value("진행 예정인 수업 2개가 이 강의실을 사용 중입니다"))
                .andExpect(jsonPath("$.details.sessions.length()").value(2));
    }

    @Test
    @DisplayName("예상하지 못한 오류는 500이고 내부 정보를 응답에 넣지 않는다. DB 제약 위반 값은 로그에도 남지 않는다")
    void unexpectedErrors(CapturedOutput output) throws Exception {
        String admin = tokens.academyAdmin(71, 7);
        given(classroomUseCase.get(7L, 1L))
                .willThrow(new IllegalStateException("SELECT secret FROM users"))
                .willThrow(new DataIntegrityViolationException("Duplicate entry 'kim@example.com'"));

        for (int i = 0; i < 2; i++) {
            MvcResult result = request(get(URL + "/1"), admin)
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                    .andReturn();
            assertThat(result.getResponse().getContentAsString()).doesNotContain("SELECT", "kim@example.com");
        }

        assertThat(output).contains("event=request_failed status=500 reason=INTERNAL_ERROR")
                .contains("IllegalStateException")
                .contains("reason=DATA_INTEGRITY_VIOLATION")
                .doesNotContain("kim@example.com");
    }

    @Test
    @DisplayName("없는 주소는 404, 지원하지 않는 메서드는 405도 같은 모양으로 답한다")
    void springMvcErrors() throws Exception {
        String admin = tokens.academyAdmin(71, 7);

        request(get("/api/no-such-path"), admin).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        request(put(URL + "/1"), admin).andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    @DisplayName("CORS는 설정한 주소에만 쿠키를 허용하고 X-Trace-Id를 읽게 한다")
    void cors() throws Exception {
        mockMvc.perform(options(URL).header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mockMvc.perform(get(URL + "/1").header("Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Expose-Headers", "X-Trace-Id"));
        mockMvc.perform(options(URL).header("Origin", "https://evil.example.com")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    private ResultActions request(MockHttpServletRequestBuilder builder, String token) throws Exception {
        return mockMvc.perform(builder.header("Authorization", bearer(token)));
    }

    private ResultActions rename(String token) throws Exception {
        return request(json(patch(URL + "/1"), "{\"name\":\"새 이름\"}"), token);
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
