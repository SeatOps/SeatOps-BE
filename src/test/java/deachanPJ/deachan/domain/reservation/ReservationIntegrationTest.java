package deachanPJ.deachan.domain.reservation;

import deachanPJ.deachan.domain.reservation.application.service.ReservationService;
import deachanPJ.deachan.domain.reservation.application.usecase.ReserveSeatCommand;
import deachanPJ.deachan.domain.reservation.domain.model.SeatGuardLease;
import deachanPJ.deachan.domain.reservation.domain.repository.ReservationRepository;
import deachanPJ.deachan.domain.reservation.domain.repository.SeatGuardRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TestTokenIssuer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 핵심 시나리오 1·2: 동시 좌석 예약과 같은 회차 중복 예약. 실제 MySQL·Redis를 사용한다. */
class ReservationIntegrationTest extends IntegrationTestSupport {

    private static final long ACADEMY = 9300L;
    private static final long SESSION = 9300L;
    private static final long SEAT = 9300L;
    private static final long STUDENT_ONE = 9301L;
    private static final long STUDENT_TWO = 9302L;

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired StringRedisTemplate redis;
    @Autowired ReservationRepository repository;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired Clock clock;
    @Value("${app.jwt.secret-key}") String secretKey;

    TestTokenIssuer tokens;

    @BeforeEach
    void setUp() {
        tokens = new TestTokenIssuer(secretKey);
        LocalDateTime now = LocalDateTime.now(clock);
        jdbc.update("INSERT INTO academy (id,name,status,created_at,updated_at) VALUES (9300,'예약테스트학원','ACTIVE',NOW(6),NOW(6))");
        for (long user : List.of(STUDENT_ONE, STUDENT_TWO)) {
            jdbc.update("""
                    INSERT INTO users (id,academy_id,role,status,login_id,password_hash,name,email,created_at,updated_at)
                    VALUES (?,9300,'STUDENT','ACTIVE',?,'hash','테스트',?,NOW(6),NOW(6))
                    """, user, "reservation" + user, "reservation" + user + "@example.com");
            jdbc.update("""
                    INSERT INTO student (user_id,academy_id,attendance_number,student_phone,parent_phone)
                    VALUES (?,9300,?,'01000000000','01000000001')
                    """, user, String.format("%04d", user - 9300));
        }
        jdbc.update("INSERT INTO subject (id,academy_id,name,created_at,updated_at) VALUES (9300,9300,'예약과목',NOW(6),NOW(6))");
        jdbc.update("INSERT INTO instructor (id,academy_id,name,created_at,updated_at) VALUES (9300,9300,'예약강사',NOW(6),NOW(6))");
        jdbc.update("""
                INSERT INTO course (id,academy_id,subject_id,instructor_id,grade,name,created_at,updated_at)
                VALUES (9300,9300,9300,9300,'COMMON','예약수업',NOW(6),NOW(6))
                """);
        for (long user : List.of(STUDENT_ONE, STUDENT_TWO)) {
            jdbc.update("INSERT INTO enrollment (academy_id,user_id,course_id,created_at) VALUES (9300,?,9300,NOW(6))",
                    user);
        }
        jdbc.update("INSERT INTO classroom (id,academy_id,name,created_at,updated_at) VALUES (9300,9300,'예약강의실',NOW(6),NOW(6))");
        jdbc.update("""
                INSERT INTO seat_template (id,academy_id,classroom_id,name,created_at,updated_at)
                VALUES (9300,9300,9300,'예약배치',NOW(6),NOW(6))
                """);
        jdbc.update("""
                INSERT INTO template_version
                    (id,academy_id,template_id,version_no,layout_json,content_hash,row_count,col_count,seat_count,created_at)
                VALUES (9300,9300,9300,1,'{}',REPEAT('a',64),1,1,1,NOW(6))
                """);
        jdbc.update("INSERT INTO seat (id,academy_id,version_id,seat_number,row_idx,col_idx) VALUES (9300,9300,9300,'12',1,1)");
        jdbc.update("""
                INSERT INTO course_session
                    (id,academy_id,course_id,classroom_id,template_version_id,starts_at,ends_at,
                     reservation_open_at,reservation_close_at,created_at,updated_at)
                VALUES (9300,9300,9300,9300,9300,?,?,?,?,NOW(6),NOW(6))
                """, Timestamp.valueOf(now.plusDays(1)), Timestamp.valueOf(now.plusDays(2)),
                Timestamp.valueOf(now.minusHours(1)), Timestamp.valueOf(now.plusHours(1)));
    }

    @AfterEach
    void tearDown() {
        redis.delete("seat-guard:" + SESSION + ":" + SEAT);
        for (String table : List.of("reservation", "blocked_seat", "course_session", "seat", "template_version",
                "seat_template", "classroom", "enrollment", "course", "subject", "instructor", "student", "users",
                "academy")) {
            jdbc.update("DELETE FROM " + table + " WHERE " + (table.equals("academy") ? "id" : "academy_id")
                    + " = ?", ACADEMY);
        }
    }

    @Test
    void onlyOneStudentGetsSameSeat() throws Exception {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            Future<MvcResult> first = executor.submit(() -> reserveTogether(STUDENT_ONE, ready, start));
            Future<MvcResult> second = executor.submit(() -> reserveTogether(STUDENT_TWO, ready, start));
            ready.await();
            start.countDown();

            assertThat(List.of(first.get().getResponse().getStatus(), second.get().getResponse().getStatus()))
                    .containsExactlyInAnyOrder(201, 409);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservation WHERE session_id = 9300",
                    Integer.class)).isEqualTo(1);
        }
    }

    @Test
    void sameStudentCannotReserveSessionTwice() throws Exception {
        mockMvc.perform(request(STUDENT_ONE)).andExpect(status().isCreated());
        mockMvc.perform(request(STUDENT_ONE)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_RESERVED_SESSION"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservation WHERE session_id = 9300",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void databaseUniqueConstraintStillProtectsSeatWhenRedisIsUnavailable() throws Exception {
        SeatGuardRepository unavailable = new SeatGuardRepository() {
            @Override
            public SeatGuardLease acquire(Long academyId, Long sessionId, Long seatId) {
                return SeatGuardLease.unavailable();
            }

            @Override
            public void release(Long academyId, Long sessionId, Long seatId, SeatGuardLease lease) {
            }
        };
        ReservationService service = new ReservationService(
                repository, unavailable, new TransactionTemplate(transactionManager), clock);
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            Future<Boolean> first = executor.submit(() -> reserveWithoutRedis(service, STUDENT_ONE, ready, start));
            Future<Boolean> second = executor.submit(() -> reserveWithoutRedis(service, STUDENT_TWO, ready, start));
            ready.await();
            start.countDown();
            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(true, false);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservation WHERE session_id = 9300",
                    Integer.class)).isEqualTo(1);
        }
    }

    private boolean reserveWithoutRedis(
            ReservationService service, long user, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        start.await();
        try {
            service.reserve(new ReserveSeatCommand(ACADEMY, user, SESSION, SEAT));
            return true;
        } catch (ConflictException e) {
            return false;
        }
    }

    private MvcResult reserveTogether(long user, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        start.await();
        return mockMvc.perform(request(user)).andReturn();
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request(long user) {
        return post("/api/me/reservations")
                .header("Authorization", "Bearer " + tokens.student(user, ACADEMY))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sessionId\":9300,\"seatId\":9300}");
    }
}
