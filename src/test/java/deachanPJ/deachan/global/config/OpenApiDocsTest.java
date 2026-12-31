package deachanPJ.deachan.global.config;

import deachanPJ.deachan.domain.auth.application.usecase.AcademySwitchUseCase;
import deachanPJ.deachan.domain.auth.presentation.api.AcademySwitchController;
import deachanPJ.deachan.domain.course.application.usecase.InstructorUseCase;
import deachanPJ.deachan.domain.course.application.usecase.SubjectUseCase;
import deachanPJ.deachan.domain.course.presentation.api.InstructorController;
import deachanPJ.deachan.domain.course.presentation.api.SubjectController;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * API 문서는 로그인 없이 GET으로만 열리고, 컨트롤러가 받는 로그인 사용자는 문서에 파라미터로 드러나지 않는다.
 * 전체 앱 대신 컨트롤러·시큐리티·springdoc만 띄운다.
 */
@WebMvcTest({SubjectController.class, InstructorController.class, AcademySwitchController.class})
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class, SwaggerConfig.class,
        SwaggerUiConfigProperties.class, SwaggerUiOAuthProperties.class})
@Import(OpenApiConfig.class)
class OpenApiDocsTest extends WebMvcTestSupport {

    @MockitoBean
    SubjectUseCase subjectUseCase;

    @MockitoBean
    InstructorUseCase instructorUseCase;

    @MockitoBean
    AcademySwitchUseCase academySwitchUseCase;

    @Test
    @DisplayName("로그인 없이 문서 JSON을 GET으로 받고, 과목 API와 Bearer 인증이 들어 있다")
    void apiDocs_public() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/subjects'].post.summary").value("과목 등록 (ADM-14)"))
                .andExpect(jsonPath("$.paths['/api/subjects'].get").exists())
                .andExpect(jsonPath("$.paths['/api/subjects/{subjectId}'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/subjects/{subjectId}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/instructors'].post.summary").value("강사 등록 (ADM-21)"))
                .andExpect(jsonPath("$.paths['/api/instructors'].get.summary").value("강사 목록 조회 (ADM-22)"))
                .andExpect(jsonPath("$.paths['/api/instructors'].post.responses['409'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/GlobalApiErrorResponse"))
                .andExpect(jsonPath("$.paths['/api/instructors/{instructorId}'].patch.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/instructors/{instructorId}'].patch.responses['404'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/GlobalApiErrorResponse"))
                .andExpect(jsonPath("$.paths['/api/instructors/{instructorId}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/instructors/{instructorId}'].delete.responses['409'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/GlobalApiErrorResponse"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    @DisplayName("애노테이션을 따로 달지 않아도 검증 규칙과 성공 응답 모양이 문서에 들어간다")
    void apiDocs_infersFromCode() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.SubjectRequest.required", hasItem("name")))
                .andExpect(jsonPath("$.components.schemas.SubjectRequest.properties.name.maxLength").value(30))
                .andExpect(jsonPath("$.paths['/api/subjects'].post.responses['201'].content['*/*'].schema['$ref']")
                        .value("#/components/schemas/SubjectResponse"))
                .andExpect(jsonPath("$.paths['/api/subjects/{subjectId}'].patch.responses['200']").exists());
    }

    @Test
    @DisplayName("404·409 같은 실패 응답은 성공 모양이 아니라 GlobalApiErrorResponse 모양이다")
    void apiDocs_errorResponsesUseErrorSchema() throws Exception {
        String error = "#/components/schemas/GlobalApiErrorResponse";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/subjects'].post.responses['409'].content['application/json'].schema['$ref']")
                        .value(error))
                .andExpect(jsonPath("$.paths['/api/subjects/{subjectId}'].patch.responses['404'].content['application/json'].schema['$ref']")
                        .value(error))
                .andExpect(jsonPath("$.paths['/api/subjects/{subjectId}'].delete.responses['409'].content['application/json'].schema['$ref']")
                        .value(error))
                .andExpect(jsonPath("$.components.schemas.GlobalApiErrorResponse.properties.code").exists());
    }

    @Test
    @DisplayName("과목 API 문서에 로그인 사용자(user·academyId)가 요청 파라미터로 나오지 않는다")
    void apiDocs_hidesLoginUser() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/subjects'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/subjects/{subjectId}'].patch.parameters[*].name",
                        not(hasItem("user"))))
                .andExpect(jsonPath("$.paths['/api/subjects/{subjectId}'].patch.parameters[*].name",
                        not(hasItem("academyId"))));
    }

    @Test
    @DisplayName("다른 컨트롤러의 로그인 사용자도 문서에서 빠진다(경로 변수만 남는다)")
    void apiDocs_hidesLoginUserEverywhere() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/internal/academies/{academyId}/switch'].post.parameters[*].name")
                        .value(contains("academyId")));
    }

    @Test
    @DisplayName("Swagger 화면은 로그인 없이 열린다")
    void swaggerUi_public() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("문서 주소도 GET 말고는 열지 않는다")
    void apiDocs_postIsNotPublic() throws Exception {
        mockMvc.perform(post("/v3/api-docs")).andExpect(status().isUnauthorized());
    }
}
