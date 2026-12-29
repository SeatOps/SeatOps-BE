package deachanPJ.deachan.domain.auth;

import com.jayway.jsonpath.JsonPath;
import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 핵심 통합 시나리오 6(역할별 권한)과 7(로그아웃·변조 토큰). 실제 로그인으로 받은 토큰만 쓴다. */
class AuthFlowIntegrationTest extends IntegrationTestSupport {

    private static final String PASSWORD = "abcd1234";
    private static final long SUPER_ADMIN = 1L;
    private static final long ACADEMY_ADMIN = 71L;
    private static final long STUDENT = 72L;
    private static final long CLASSROOM = 701L;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    PasswordEncoder passwordEncoder;

    TenantFixture fixture;

    @BeforeEach
    void setUp() {
        fixture = new TenantFixture(jdbcTemplate);
        fixture.insertAcademy(7L, "ACTIVE");
        fixture.insertUser(SUPER_ADMIN, null, "SUPER_ADMIN", "ACTIVE");
        fixture.insertUser(ACADEMY_ADMIN, 7L, "ACADEMY_ADMIN", "ACTIVE");
        fixture.insertUser(STUDENT, 7L, "STUDENT", "ACTIVE");
        fixture.insertClassroom(CLASSROOM, 7L, "A");
        jdbcTemplate.update("UPDATE users SET password = ?", passwordEncoder.encode(PASSWORD));
    }

    @AfterEach
    void tearDown() {
        fixture.deleteAll();
    }

    @Test
    @DisplayName("시나리오 7: 로그아웃한 토큰과 변조한 토큰은 재발급을 거부하고, 이미 쓴 토큰이 다시 오면 모든 기기를 끊는다")
    void refreshRejection() throws Exception {
        Cookie phone = login(STUDENT, "STUDENT").getCookie("refreshToken");
        Cookie laptop = login(STUDENT, "STUDENT").getCookie("refreshToken");
        Cookie tablet = login(STUDENT, "STUDENT").getCookie("refreshToken");

        // 로그아웃: 그 기기만 끊긴다
        mockMvc.perform(post("/api/auth/logout").cookie(phone).header("Origin", "http://localhost:5173"))
                .andExpect(status().isNoContent());
        expectInvalid(refresh(phone.getValue()));

        // 변조: 서명이 맞지 않으므로 거절하고 원래 세션은 그대로다
        String[] parts = laptop.getValue().split("\\.");
        expectInvalid(refresh(parts[0] + "." + parts[1] + "." + new StringBuilder(parts[2]).reverse()));

        // 정상 재발급 뒤 옛 토큰이 다시 오면 탈취로 보고 새 토큰과 다른 기기까지 끊는다
        String rotated = refresh(laptop.getValue()).andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn().getResponse().getCookie("refreshToken").getValue();
        assertThat(rotated).isNotEqualTo(laptop.getValue());
        expectInvalid(refresh(laptop.getValue()));
        expectInvalid(refresh(rotated));
        expectInvalid(refresh(tablet.getValue()));
    }

    @Test
    @DisplayName("시나리오 6: 학생은 관리자 API, 학원 관리자와 전환한 슈퍼어드민은 슈퍼어드민 전용 API를 쓸 수 없다")
    void roleBoundaries() throws Exception {
        String student = accessToken(login(STUDENT, "STUDENT"));
        String academyAdmin = accessToken(login(ACADEMY_ADMIN, "ADMIN"));
        String superAdmin = accessToken(login(SUPER_ADMIN, "ADMIN"));

        readClassroom(student).andExpect(status().isForbidden());
        readClassroom(academyAdmin).andExpect(status().isOk());
        switchAcademy(student).andExpect(status().isForbidden());
        switchAcademy(academyAdmin).andExpect(status().isForbidden());

        // 슈퍼어드민은 전환해야 관리자 API를 쓰고, 전환 토큰으로는 다시 전환할 수 없다
        readClassroom(superAdmin).andExpect(status().isForbidden());
        String switched = accessToken(switchAcademy(superAdmin).andExpect(status().isOk()).andReturn().getResponse());
        readClassroom(switched).andExpect(status().isOk());
        switchAcademy(switched).andExpect(status().isForbidden());
    }

    private MockHttpServletResponse login(long userId, String entry) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"username":"user%d","password":"%s","entry":"%s"}
                        """.formatted(userId, PASSWORD, entry)))
                .andExpect(status().isOk())
                .andReturn().getResponse();
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/token/refresh")
                .cookie(new Cookie("refreshToken", refreshToken)).header("Origin", "http://localhost:5173"));
    }

    private void expectInvalid(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    private ResultActions readClassroom(String token) throws Exception {
        return mockMvc.perform(
                get("/api/sample-classrooms/{id}", CLASSROOM).header("Authorization", "Bearer " + token));
    }

    private ResultActions switchAcademy(String token) throws Exception {
        return mockMvc.perform(post("/api/internal/academies/7/switch").header("Authorization", "Bearer " + token));
    }

    private String accessToken(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.accessToken");
    }
}
