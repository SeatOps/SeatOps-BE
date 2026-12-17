package deachanPJ.deachan.tenant;

import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import deachanPJ.deachan.support.TestTokenIssuer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 핵심 통합 시나리오 9. 학원 간 격리: 필터부터 실제 DB까지 전부 거친다. */
class TenantIsolationIntegrationTest extends IntegrationTestSupport {

    private static final long ACADEMY_7_ADMIN = 71L;
    private static final long ACADEMY_7_STUDENT = 72L;
    private static final long ACADEMY_7_CLASSROOM = 701L;
    private static final long ACADEMY_8_CLASSROOM = 801L;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Value("${app.jwt.secret-key}")
    String secretKey;

    TestTokenIssuer tokens;
    TenantFixture fixture;

    @BeforeEach
    void setUp() {
        tokens = new TestTokenIssuer(secretKey);
        fixture = new TenantFixture(jdbcTemplate);
        fixture.insertAcademy(7L, "ACTIVE");
        fixture.insertAcademy(8L, "ACTIVE");
        fixture.insertUser(ACADEMY_7_ADMIN, 7L, "ACADEMY_ADMIN", "ACTIVE");
        fixture.insertUser(ACADEMY_7_STUDENT, 7L, "STUDENT", "ACTIVE");
        fixture.insertClassroom(ACADEMY_7_CLASSROOM, 7L, "7학원 강의실");
        fixture.insertClassroom(ACADEMY_8_CLASSROOM, 8L, "8학원 강의실");
    }

    @AfterEach
    void tearDown() {
        fixture.deleteAll();
    }

    @Test
    @DisplayName("학원 7 관리자가 학원 8 리소스를 조회·수정하면 404이고 데이터는 그대로다")
    void otherAcademyResourceIsNotFound() throws Exception {
        String admin = "Bearer " + tokens.academyAdmin(ACADEMY_7_ADMIN, 7L);

        mockMvc.perform(get("/api/sample-classrooms/{id}", ACADEMY_7_CLASSROOM).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("7학원 강의실"));

        mockMvc.perform(get("/api/sample-classrooms/{id}", ACADEMY_8_CLASSROOM).header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SAMPLE_CLASSROOM_NOT_FOUND"));

        mockMvc.perform(patch("/api/sample-classrooms/{id}", ACADEMY_8_CLASSROOM).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"빼앗기\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SAMPLE_CLASSROOM_NOT_FOUND"));

        assertThat(fixture.classroomName(ACADEMY_8_CLASSROOM)).isEqualTo("8학원 강의실");
    }

    @Test
    @DisplayName("STUDENT가 관리자 API를 부르면 자기 학원 것이어도 403이다")
    void studentCannotUseAdminApi() throws Exception {
        mockMvc.perform(get("/api/sample-classrooms/{id}", ACADEMY_7_CLASSROOM)
                        .header("Authorization", "Bearer " + tokens.student(ACADEMY_7_STUDENT, 7L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
