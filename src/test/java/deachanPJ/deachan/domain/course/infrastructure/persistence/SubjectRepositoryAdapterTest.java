package deachanPJ.deachan.domain.course.infrastructure.persistence;

import deachanPJ.deachan.domain.course.domain.exception.SubjectErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Subject;
import deachanPJ.deachan.domain.course.domain.model.SubjectSummary;
import deachanPJ.deachan.domain.course.domain.repository.SubjectRepository;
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
class SubjectRepositoryAdapterTest extends IntegrationTestSupport {

    static final long ACADEMY_ID = 1L;
    static final long OTHER_ACADEMY_ID = 2L;
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 10, 0);

    @Autowired
    SubjectRepository subjectRepository;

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
    @DisplayName("등록하면 id가 생기고 같은 학원으로 조회된다")
    void save_new() {
        Subject saved = subjectRepository.save(Subject.create(ACADEMY_ID, "국어"));

        assertThat(saved.id()).isNotNull();
        assertThat(subjectRepository.findById(ACADEMY_ID, saved.id())).contains(saved);
        assertThat(subjectRepository.findById(OTHER_ACADEMY_ID, saved.id())).isEmpty();
    }

    @Test
    @DisplayName("같은 학원에 같은 이름을 두 번 저장하면 409다. 다른 학원은 같은 이름을 쓸 수 있다")
    void save_duplicated_conflict() {
        subjectRepository.save(Subject.create(ACADEMY_ID, "국어"));

        assertThatThrownBy(() -> subjectRepository.save(Subject.create(ACADEMY_ID, "국어")))
                .isInstanceOfSatisfying(ConflictException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(SubjectErrorCode.SUBJECT_NAME_DUPLICATED));
        assertThat(subjectRepository.save(Subject.create(OTHER_ACADEMY_ID, "국어")).id()).isNotNull();
    }

    @Test
    @DisplayName("삭제한 과목 이름은 다시 등록할 수 있고, 삭제한 과목은 조회·중복 검사에서 빠진다")
    void delete_thenReuseName() {
        Subject old = subjectRepository.save(Subject.create(ACADEMY_ID, "국어"));

        subjectRepository.delete(ACADEMY_ID, old.id(), NOW);

        assertThat(subjectRepository.findById(ACADEMY_ID, old.id())).isEmpty();
        assertThat(findLocked(ACADEMY_ID, old.id())).isEmpty();
        assertThat(subjectRepository.save(Subject.create(ACADEMY_ID, "국어")).id()).isNotEqualTo(old.id());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM subject WHERE subject_id = ?", LocalDateTime.class, old.id())).isEqualTo(NOW);
    }

    @Test
    @DisplayName("잠금 조회는 트랜잭션 안에서 이 학원의 삭제되지 않은 과목만 찾는다")
    void findByIdForUpdate() {
        Subject korean = subjectRepository.save(Subject.create(ACADEMY_ID, "국어"));

        assertThat(findLocked(ACADEMY_ID, korean.id())).contains(korean);
        assertThat(findLocked(OTHER_ACADEMY_ID, korean.id())).isEmpty();
    }

    @Test
    @DisplayName("이름 수정이 과목을 잠그고 있으면 삭제는 기다렸다가 진행되고, 삭제 표시가 되살아나지 않는다")
    void lock_serializesRenameAndDelete() throws Exception {
        Subject korean = subjectRepository.save(Subject.create(ACADEMY_ID, "국어"));
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch releaseRename = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> rename = pool.submit(() -> transactionTemplate.executeWithoutResult(status -> {
                subjectRepository.findByIdForUpdate(ACADEMY_ID, korean.id()).orElseThrow();
                locked.countDown();
                await(releaseRename);
                subjectRepository.save(new Subject(korean.id(), ACADEMY_ID, "문학"));
            }));
            assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();
            Future<?> delete = pool.submit(() -> transactionTemplate.executeWithoutResult(status -> {
                subjectRepository.findByIdForUpdate(ACADEMY_ID, korean.id()).orElseThrow();
                subjectRepository.delete(ACADEMY_ID, korean.id(), NOW);
            }));

            // 수정이 잠금을 쥐고 있는 동안 삭제는 끝나지 않는다
            assertThatThrownBy(() -> delete.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT deleted_at FROM subject WHERE subject_id = ?", LocalDateTime.class, korean.id())).isNull();

            releaseRename.countDown();
            rename.get(10, TimeUnit.SECONDS);
            delete.get(10, TimeUnit.SECONDS);

            assertThat(jdbcTemplate.queryForMap("SELECT name, deleted_at FROM subject WHERE subject_id = ?", korean.id()))
                    .containsEntry("name", "문학")
                    .extractingByKey("deleted_at").isNotNull();
        } finally {
            releaseRename.countDown();
            pool.shutdownNow();
        }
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

    @Test
    @DisplayName("이름을 바꾸면 저장되고, 다른 과목 이름으로 바꾸면 409다")
    void save_rename() {
        Subject korean = subjectRepository.save(Subject.create(ACADEMY_ID, "국어"));
        subjectRepository.save(Subject.create(ACADEMY_ID, "수학"));

        Subject renamed = subjectRepository.save(new Subject(korean.id(), ACADEMY_ID, "문학"));

        assertThat(renamed.name()).isEqualTo("문학");
        assertThat(subjectRepository.findById(ACADEMY_ID, korean.id()).orElseThrow().name()).isEqualTo("문학");
        assertThatThrownBy(() -> subjectRepository.save(new Subject(korean.id(), ACADEMY_ID, "수학")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("이름 중복이 아닌 DB 제약 위반(없는 학원)은 409로 바꾸지 않고 그대로 던진다")
    void save_otherConstraint_notConflict() {
        assertThatThrownBy(() -> subjectRepository.save(Subject.create(999L, "국어")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("대소문자만 다른 이름도 같은 이름으로 보고 409다(DB collation)")
    void save_caseInsensitiveDuplicate_conflict() {
        subjectRepository.save(Subject.create(ACADEMY_ID, "Math"));

        assertThatThrownBy(() -> subjectRepository.save(Subject.create(ACADEMY_ID, "math")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    @DisplayName("다른 학원 과목이나 삭제한 과목의 이름은 바꿀 수 없다(404)")
    void save_rename_otherAcademyOrDeleted_notFound() {
        Subject other = subjectRepository.save(Subject.create(OTHER_ACADEMY_ID, "국어"));
        Subject removed = subjectRepository.save(Subject.create(ACADEMY_ID, "수학"));
        subjectRepository.delete(ACADEMY_ID, removed.id(), NOW);

        assertThatThrownBy(() -> subjectRepository.save(new Subject(other.id(), ACADEMY_ID, "문학")))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> subjectRepository.delete(ACADEMY_ID, other.id(), NOW))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> subjectRepository.save(new Subject(removed.id(), ACADEMY_ID, "문학")))
                .isInstanceOf(NotFoundException.class);
        assertThat(subjectRepository.findById(OTHER_ACADEMY_ID, other.id()).orElseThrow().name()).isEqualTo("국어");
    }

    @Test
    @DisplayName("목록은 이 학원의 삭제되지 않은 과목을 이름순으로 주고, 수업명 수는 삭제되지 않은 수업명만 센다")
    void findSummaries() {
        Subject math = subjectRepository.save(Subject.create(ACADEMY_ID, "수학"));
        Subject korean = subjectRepository.save(Subject.create(ACADEMY_ID, "국어"));
        Subject removed = subjectRepository.save(Subject.create(ACADEMY_ID, "과학"));
        subjectRepository.delete(ACADEMY_ID, removed.id(), NOW);
        subjectRepository.save(Subject.create(OTHER_ACADEMY_ID, "영어"));
        insertInstructor(10L, ACADEMY_ID);
        insertCourse(100L, korean.id(), 10L, "고1 국어", null);
        insertCourse(101L, korean.id(), 10L, "고2 국어", null);
        insertCourse(102L, korean.id(), 10L, "옛 국어", NOW);

        assertThat(subjectRepository.findSummaries(ACADEMY_ID)).containsExactly(
                new SubjectSummary(korean.id(), "국어", 2),
                new SubjectSummary(math.id(), "수학", 0));
        assertThat(subjectRepository.countActiveCourses(ACADEMY_ID, korean.id())).isEqualTo(2);
        assertThat(subjectRepository.countActiveCourses(ACADEMY_ID, math.id())).isZero();
        assertThat(subjectRepository.countActiveCourses(OTHER_ACADEMY_ID, korean.id())).isZero();
    }

    private Optional<Subject> findLocked(Long academyId, Long subjectId) {
        return transactionTemplate.execute(status -> subjectRepository.findByIdForUpdate(academyId, subjectId));
    }

    private void insertInstructor(long id, long academyId) {
        jdbcTemplate.update("""
                INSERT INTO instructor (instructor_id, academy_id, name, created_at, updated_at)
                VALUES (?, ?, ?, NOW(6), NOW(6))
                """, id, academyId, "강사" + id);
    }

    private void insertCourse(long id, long subjectId, long instructorId, String name, LocalDateTime deletedAt) {
        jdbcTemplate.update("""
                INSERT INTO course (course_id, academy_id, subject_id, instructor_id, grade, name, deleted_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'HIGH1', ?, ?, NOW(6), NOW(6))
                """, id, ACADEMY_ID, subjectId, instructorId, name, deletedAt);
    }
}
