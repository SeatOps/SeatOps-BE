package deachanPJ.deachan.domain.course.infrastructure.persistence;

import deachanPJ.deachan.domain.course.domain.exception.InstructorErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import deachanPJ.deachan.domain.course.domain.repository.InstructorRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 이름 중복 함수 인덱스, 수업명 수 집계 쿼리, 학원 조건은 실제 MySQL로 확인한다. */
class InstructorRepositoryAdapterTest extends IntegrationTestSupport {

    static final long ACADEMY_ID = 1L;
    static final long OTHER_ACADEMY_ID = 2L;
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 10, 0);

    @Autowired
    InstructorRepository instructorRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    TransactionTemplate transactionTemplate;

    TenantFixture fixture;

    @BeforeEach
    void setUp() {
        fixture = new TenantFixture(jdbcTemplate);
        fixture.insertAcademy(ACADEMY_ID, "ACTIVE");
        fixture.insertAcademy(OTHER_ACADEMY_ID, "ACTIVE");
    }

    @AfterEach
    void tearDown() {
        fixture.deleteAll();
    }

    @Test
    @DisplayName("등록하면 id가 생기고 요청한 학원·이름으로 저장된다")
    void save_new() {
        Instructor saved = instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균"));

        assertThat(saved.id()).isNotNull();
        assertThat(saved).isEqualTo(new Instructor(saved.id(), ACADEMY_ID, "신영균"));
        assertThat(jdbcTemplate.queryForMap("SELECT academy_id, name FROM instructor WHERE instructor_id = ?", saved.id()))
                .containsEntry("academy_id", ACADEMY_ID)
                .containsEntry("name", "신영균");
    }

    @Test
    @DisplayName("같은 학원에 같은 이름을 두 번 저장하면 409다. 다른 학원은 같은 이름을 쓸 수 있다")
    void save_duplicated_conflict() {
        instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균"));

        assertThatThrownBy(() -> instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균")))
                .isInstanceOfSatisfying(ConflictException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED));
        assertThat(instructorRepository.save(Instructor.create(OTHER_ACADEMY_ID, "신영균")).id()).isNotNull();
    }

    @Test
    @DisplayName("대소문자만 다른 이름도 같은 이름으로 보고 409다(DB collation)")
    void save_caseInsensitiveDuplicate_conflict() {
        instructorRepository.save(Instructor.create(ACADEMY_ID, "Kim"));

        assertThatThrownBy(() -> instructorRepository.save(Instructor.create(ACADEMY_ID, "kim")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("삭제한 강사 이름은 다시 등록할 수 있고, 삭제한 강사는 잠금 조회에서 빠진다")
    void save_reuseDeletedName() {
        Instructor old = instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균"));
        instructorRepository.delete(ACADEMY_ID, old.id(), NOW);

        assertThat(findLocked(ACADEMY_ID, old.id())).isEmpty();
        assertThat(instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균")).id()).isNotEqualTo(old.id());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM instructor WHERE instructor_id = ?", LocalDateTime.class, old.id())).isEqualTo(NOW);
    }

    @Test
    @DisplayName("이름 중복이 아닌 DB 제약 위반(없는 학원)은 409로 바꾸지 않고 그대로 던진다")
    void save_otherConstraint_notConflict() {
        assertThatThrownBy(() -> instructorRepository.save(Instructor.create(999L, "신영균")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("목록은 이 학원의 삭제되지 않은 강사를 이름순으로 주고, 수업명 수는 삭제되지 않은 수업명만 센다")
    void findSummaries() {
        Instructor shin = instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균"));
        Instructor kim = instructorRepository.save(Instructor.create(ACADEMY_ID, "김철수"));
        Instructor removed = instructorRepository.save(Instructor.create(ACADEMY_ID, "가나다"));
        instructorRepository.delete(ACADEMY_ID, removed.id(), NOW);
        Instructor other = instructorRepository.save(Instructor.create(OTHER_ACADEMY_ID, "나다라"));
        insertSubject(10L, ACADEMY_ID);
        insertSubject(20L, OTHER_ACADEMY_ID);
        insertCourse(100L, ACADEMY_ID, 10L, kim.id(), "고1 수학", null);
        insertCourse(101L, ACADEMY_ID, 10L, kim.id(), "고2 수학", null);
        insertCourse(102L, ACADEMY_ID, 10L, kim.id(), "옛 수학", NOW);
        insertCourse(103L, OTHER_ACADEMY_ID, 20L, other.id(), "다른 학원 수학", null);

        assertThat(instructorRepository.findSummaries(ACADEMY_ID)).containsExactly(
                new InstructorSummary(kim.id(), "김철수", 2),
                new InstructorSummary(shin.id(), "신영균", 0));
        assertThat(instructorRepository.findSummaries(OTHER_ACADEMY_ID)).containsExactly(
                new InstructorSummary(other.id(), "나다라", 1));
        assertThat(instructorRepository.countActiveCourses(ACADEMY_ID, kim.id())).isEqualTo(2);
        assertThat(instructorRepository.countActiveCourses(ACADEMY_ID, shin.id())).isZero();
        assertThat(instructorRepository.countActiveCourses(ACADEMY_ID, other.id())).isZero();
    }

    @Test
    @DisplayName("잠금 조회는 트랜잭션 안에서 이 학원의 삭제되지 않은 강사만 찾는다")
    void findByIdForUpdate() {
        Instructor shin = instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균"));

        assertThat(findLocked(ACADEMY_ID, shin.id())).contains(shin);
        assertThat(findLocked(OTHER_ACADEMY_ID, shin.id())).isEmpty();
    }

    @Test
    @DisplayName("이름을 바꾸면 저장되고, 다른 강사 이름으로 바꾸면 409다")
    void save_rename() {
        Instructor shin = instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균"));
        instructorRepository.save(Instructor.create(ACADEMY_ID, "김철수"));

        Instructor renamed = instructorRepository.save(new Instructor(shin.id(), ACADEMY_ID, "이영희"));

        assertThat(renamed.name()).isEqualTo("이영희");
        assertThat(findLocked(ACADEMY_ID, shin.id()).orElseThrow().name()).isEqualTo("이영희");
        assertThatThrownBy(() -> instructorRepository.save(new Instructor(shin.id(), ACADEMY_ID, "김철수")))
                .isInstanceOfSatisfying(ConflictException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED));
    }

    @Test
    @DisplayName("다른 학원 강사나 삭제한 강사는 고치거나 지울 수 없다(404)")
    void rename_delete_otherAcademyOrDeleted_notFound() {
        Instructor other = instructorRepository.save(Instructor.create(OTHER_ACADEMY_ID, "신영균"));
        Instructor removed = instructorRepository.save(Instructor.create(ACADEMY_ID, "김철수"));
        instructorRepository.delete(ACADEMY_ID, removed.id(), NOW);

        assertThatThrownBy(() -> instructorRepository.save(new Instructor(other.id(), ACADEMY_ID, "이영희")))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> instructorRepository.delete(ACADEMY_ID, other.id(), NOW))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> instructorRepository.save(new Instructor(removed.id(), ACADEMY_ID, "이영희")))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> instructorRepository.delete(ACADEMY_ID, removed.id(), NOW))
                .isInstanceOf(NotFoundException.class);
        assertThat(jdbcTemplate.queryForMap("SELECT name, deleted_at FROM instructor WHERE instructor_id = ?", other.id()))
                .containsEntry("name", "신영균")
                .containsEntry("deleted_at", null);
    }

    @Test
    @DisplayName("이름 수정이 강사를 잠그고 있으면 삭제는 기다렸다가 진행되고, 삭제 표시가 되살아나지 않는다")
    void lock_serializesRenameAndDelete() throws Exception {
        Instructor shin = instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균"));
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch releaseRename = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> rename = pool.submit(() -> transactionTemplate.executeWithoutResult(status -> {
                instructorRepository.findByIdForUpdate(ACADEMY_ID, shin.id()).orElseThrow();
                locked.countDown();
                await(releaseRename);
                instructorRepository.save(new Instructor(shin.id(), ACADEMY_ID, "김철수"));
            }));
            assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();
            Future<?> delete = pool.submit(() -> transactionTemplate.executeWithoutResult(status -> {
                instructorRepository.findByIdForUpdate(ACADEMY_ID, shin.id()).orElseThrow();
                instructorRepository.delete(ACADEMY_ID, shin.id(), NOW);
            }));

            // 수정이 잠금을 쥐고 있는 동안 삭제는 끝나지 않는다
            assertThatThrownBy(() -> delete.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT deleted_at FROM instructor WHERE instructor_id = ?", LocalDateTime.class, shin.id())).isNull();

            releaseRename.countDown();
            rename.get(10, TimeUnit.SECONDS);
            delete.get(10, TimeUnit.SECONDS);

            assertThat(jdbcTemplate.queryForMap("SELECT name, deleted_at FROM instructor WHERE instructor_id = ?", shin.id()))
                    .containsEntry("name", "김철수")
                    .extractingByKey("deleted_at").isNotNull();
        } finally {
            releaseRename.countDown();
            pool.shutdownNow();
        }
    }

    private Optional<Instructor> findLocked(Long academyId, Long instructorId) {
        return transactionTemplate.execute(status -> instructorRepository.findByIdForUpdate(academyId, instructorId));
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("잠금 해제 신호를 받지 못함");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private void insertSubject(long id, long academyId) {
        jdbcTemplate.update("""
                INSERT INTO subject (subject_id, academy_id, name, created_at, updated_at)
                VALUES (?, ?, ?, NOW(6), NOW(6))
                """, id, academyId, "과목" + id);
    }

    private void insertCourse(long id, long academyId, long subjectId, long instructorId, String name,
                              LocalDateTime deletedAt) {
        jdbcTemplate.update("""
                INSERT INTO course (course_id, academy_id, subject_id, instructor_id, grade, name, deleted_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'HIGH1', ?, ?, NOW(6), NOW(6))
                """, id, academyId, subjectId, instructorId, name, deletedAt);
    }
}
