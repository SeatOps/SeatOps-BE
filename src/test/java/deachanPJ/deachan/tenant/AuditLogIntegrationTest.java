package deachanPJ.deachan.tenant;

import deachanPJ.deachan.sample.classroom.infrastructure.event.SampleClassroomEventListener;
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
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 학원 전환 상태의 쓰기만, 업무 변경과 같은 트랜잭션으로 audit_log에 남는다. */
class AuditLogIntegrationTest extends IntegrationTestSupport {

    private static final long SUPER_ADMIN = 1L;
    private static final long ACADEMY_7_ADMIN = 71L;
    private static final long CLASSROOM = 701L;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    SampleClassroomEventListener eventListener;

    @Value("${app.jwt.secret-key}")
    String secretKey;

    TenantFixture fixture;
    String switched;
    String academyAdmin;

    @BeforeEach
    void setUp() {
        TestTokenIssuer tokens = new TestTokenIssuer(secretKey);
        switched = "Bearer " + tokens.switchedSuperAdmin(SUPER_ADMIN, 7L);
        academyAdmin = "Bearer " + tokens.academyAdmin(ACADEMY_7_ADMIN, 7L);

        fixture = new TenantFixture(jdbcTemplate);
        fixture.insertAcademy(7L, "ACTIVE");
        fixture.insertUser(SUPER_ADMIN, null, "SUPER_ADMIN", "ACTIVE");
        fixture.insertUser(ACADEMY_7_ADMIN, 7L, "ACADEMY_ADMIN", "ACTIVE");
        fixture.insertClassroom(CLASSROOM, 7L, "원래 이름");
        eventListener.handled().clear();
    }

    @AfterEach
    void tearDown() {
        fixture.deleteAll();
    }

    @Test
    @DisplayName("전환 상태의 쓰기만 누가·어디서·무엇을 했는지 남기고, 조회와 학원 관리자의 쓰기는 남기지 않는다")
    void recordsOnlySwitchedWrites() throws Exception {
        mockMvc.perform(get("/api/sample-classrooms/{id}", CLASSROOM).header("Authorization", switched))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/sample-classrooms/{id}", CLASSROOM).header("Authorization", academyAdmin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"원장이 고침\"}"))
                .andExpect(status().isOk());
        assertThat(auditLogs()).isEmpty();

        mockMvc.perform(patch("/api/sample-classrooms/{id}", CLASSROOM).header("Authorization", switched)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"대신 고침\"}"))
                .andExpect(status().isOk());

        assertThat(auditLogs()).singleElement().satisfies(log -> assertThat(log)
                .containsEntry("actor_user_id", SUPER_ADMIN)
                .containsEntry("academy_id", 7L)
                .containsEntry("action", "SAMPLE_CLASSROOM_RENAME")
                .containsEntry("http_method", "PATCH")
                .containsEntry("api_path", "/api/sample-classrooms/" + CLASSROOM)
                .containsEntry("target_type", "SAMPLE_CLASSROOM")
                .containsEntry("target_id", String.valueOf(CLASSROOM)));
        assertThat(fixture.classroomName(CLASSROOM)).isEqualTo("대신 고침");
    }

    @Test
    @DisplayName("기록에 실패하면 업무 변경도 취소되고, 커밋 후 이벤트는 성공한 요청에서만 돈다")
    void auditFailureRollsBackBusinessChange() throws Exception {
        create("/api/sample-classrooms/broken-audit", "취소될 강의실")
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));

        assertThat(classroomIds("취소될 강의실")).isEmpty();
        assertThat(auditLogs()).isEmpty();

        String traceId = create("/api/sample-classrooms", "남을 강의실")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("X-Trace-Id");

        Long createdId = classroomIds("남을 강의실").getFirst();
        assertThat(auditLogs()).singleElement().satisfies(log -> assertThat(log)
                .containsEntry("action", "SAMPLE_CLASSROOM_CREATE")
                .containsEntry("target_id", String.valueOf(createdId)));
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(eventListener.handled()).singleElement().satisfies(handled -> {
                    assertThat(handled.classroomId()).isEqualTo(createdId);
                    assertThat(handled.thread()).startsWith("event-");
                    assertThat(handled.traceId()).isEqualTo(traceId);
                }));
    }

    private ResultActions create(String path, String name) throws Exception {
        return mockMvc.perform(post(path).header("Authorization", switched)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + name + "\"}"));
    }

    private List<Map<String, Object>> auditLogs() {
        return jdbcTemplate.queryForList("SELECT * FROM audit_log");
    }

    private List<Long> classroomIds(String name) {
        return jdbcTemplate.queryForList("SELECT classroom_id FROM classroom WHERE name = ?", Long.class, name);
    }
}
