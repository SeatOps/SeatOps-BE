package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomUseCase;
import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomCommand;
import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomResult;
import deachanPJ.deachan.domain.classroom.domain.exception.ClassroomErrorCode;
import deachanPJ.deachan.domain.classroom.domain.model.CellType;
import deachanPJ.deachan.domain.classroom.domain.model.Classroom;
import deachanPJ.deachan.domain.classroom.domain.model.ClassroomSummary;
import deachanPJ.deachan.domain.classroom.domain.model.LayoutCell;
import deachanPJ.deachan.domain.classroom.domain.model.Seat;
import deachanPJ.deachan.domain.classroom.domain.model.SeatLayout;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;
import deachanPJ.deachan.domain.classroom.domain.repository.ClassroomRepository;
import deachanPJ.deachan.domain.classroom.domain.repository.SeatTemplateRepository;
import deachanPJ.deachan.domain.classroom.domain.repository.TemplateVersionRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.InvalidField;
import deachanPJ.deachan.global.error.ValidationException;
import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/** 조인 쿼리, UNIQUE 제약, JSON 컬럼은 실제 MySQL로 확인한다. */
class ClassroomPersistenceTest extends IntegrationTestSupport {

    @Autowired
    ClassroomUseCase classroomUseCase;
    @Autowired
    ClassroomRepository classroomRepository;
    @Autowired
    SeatTemplateRepository seatTemplateRepository;
    @Autowired
    TemplateVersionRepository templateVersionRepository;
    @Autowired
    LayoutJsonConverter layoutJsonConverter;
    @Autowired
    JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        TenantFixture fixture = new TenantFixture(jdbcTemplate);
        fixture.insertAcademy(7, "ACTIVE");
        fixture.insertAcademy(8, "ACTIVE");
    }

    @AfterEach
    void tearDown() {
        new TenantFixture(jdbcTemplate).deleteAll();
    }

    @Test
    @DisplayName("목록은 내 학원의 삭제 안 된 강의실을 이름순으로, 최신 버전 값과 함께 준다")
    void findSummaries_latestVersionExcludesDeletedSortedByName() {
        CreateClassroomResult na = create(7L, "나");
        SeatLayout bigger = new SeatLayout(4, 5, List.of(seat(1, 1, "1"), seat(1, 2, "2"), seat(1, 3, "3")));
        templateVersionRepository.save(new TemplateVersion(null, 7L, na.templateId(), 2, bigger,
                TemplateVersion.first(7L, na.templateId(), bigger).seats()));
        create(7L, "가");
        delete(create(7L, "다").classroomId());
        create(8L, "라");

        assertThat(classroomRepository.findSummaries(7L))
                .extracting(ClassroomSummary::name, ClassroomSummary::versionNo, ClassroomSummary::rows,
                        ClassroomSummary::cols, ClassroomSummary::seatCount)
                .containsExactly(tuple("가", 1, 2, 3, 2), tuple("나", 2, 4, 5, 3));
        assertThat(classroomRepository.findSummaries(7L)).allMatch(s -> s.updatedAt() != null);
    }

    @Test
    @DisplayName("다른 학원 ID로는 강의실, 템플릿, 버전이 모두 보이지 않는다")
    void otherAcademy_isEmpty() {
        CreateClassroomResult created = create(7L, "601호");
        Long versionId = latest(created).id();

        assertThat(classroomRepository.findById(8L, created.classroomId())).isEmpty();
        assertThat(seatTemplateRepository.findDefault(8L, created.classroomId())).isEmpty();
        assertThat(templateVersionRepository.findById(8L, versionId)).isEmpty();
        assertThat(templateVersionRepository.findLatest(8L, created.templateId())).isEmpty();
    }

    @Test
    @DisplayName("같은 이름이 동시에 저장돼 사전 확인을 지나쳐도 UNIQUE가 막고 409로 바뀐다")
    void sameName_409() {
        create(7L, "601호");

        assertThatThrownBy(() -> classroomRepository.save(new Classroom(null, 7L, "601호")))
                .isInstanceOf(ConflictException.class)
                .extracting("errorCode").isEqualTo(ClassroomErrorCode.CLASSROOM_NAME_DUPLICATED);
    }

    @Test
    @DisplayName("삭제한 강의실의 이름은 다시 쓸 수 있고 목록에는 새 것만 보인다")
    void deletedName_canBeReused() {
        delete(create(7L, "601호").classroomId());

        CreateClassroomResult recreated = create(7L, "601호");

        assertThat(classroomRepository.findSummaries(7L))
                .extracting(ClassroomSummary::classroomId).containsExactly(recreated.classroomId());
    }

    @Test
    @DisplayName("저장한 배치를 다시 읽으면 내용이 같고, 좌석 ID가 있고, 해시는 저장 전 JSON 기준이다")
    void savedVersion_roundTrips() {
        CreateClassroomResult created = create(7L, "601호");

        TemplateVersion found = latest(created);

        assertThat(found.layout()).isEqualTo(layout());
        assertThat(found.seats()).extracting(Seat::seatNumber).containsExactly("1", "2");
        assertThat(found.seats()).allMatch(seat -> seat.id() != null);
        assertThat(templateVersionRepository.findById(7L, found.id())).contains(found);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT content_hash FROM template_version WHERE template_version_id = ?", String.class, found.id()))
                .isEqualTo(layoutJsonConverter.hash(layoutJsonConverter.toJson(layout())));
    }

    @Test
    @DisplayName("강의실이 삭제돼도 지난 회차가 쓰던 배치는 볼 수 있다")
    void deletedClassroom_layoutStillReadable() {
        CreateClassroomResult created = create(7L, "601호");
        Long versionId = latest(created).id();

        delete(created.classroomId());

        assertThat(classroomRepository.findById(7L, created.classroomId())).isEmpty();
        assertThat(templateVersionRepository.findById(7L, versionId)).isPresent();
    }

    @Test
    @DisplayName("DB만 같은 번호로 보는 좌석이면 400이고 강의실도 남지 않는다")
    void dbOnlyDuplicate_400_rollsBack() {
        SeatLayout layout = new SeatLayout(2, 3, List.of(seat(1, 1, "が1"), seat(1, 2, "か1")));

        assertThatThrownBy(() -> classroomUseCase.create(new CreateClassroomCommand(7L, "601호", layout)))
                .isInstanceOfSatisfying(ValidationException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ClassroomErrorCode.DUPLICATE_SEAT_NUMBER);
                    assertThat(e.getDetails()).containsEntry("errors",
                            List.of(new InvalidField("layout.cells", "좌석 번호가 중복됩니다")));
                });

        assertThat(count("classroom")).isZero();
        assertThat(count("template_version")).isZero();
    }

    private CreateClassroomResult create(Long academyId, String name) {
        return classroomUseCase.create(new CreateClassroomCommand(academyId, name, layout()));
    }

    private TemplateVersion latest(CreateClassroomResult created) {
        return templateVersionRepository.findLatest(7L, created.templateId()).orElseThrow();
    }

    private void delete(Long classroomId) {
        jdbcTemplate.update("UPDATE classroom SET deleted_at = NOW(6) WHERE classroom_id = ?", classroomId);
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private static SeatLayout layout() {
        return new SeatLayout(2, 3, List.of(
                seat(1, 1, "1"), seat(1, 3, "2"), new LayoutCell(2, 1, CellType.TV, "TV", 1, 3)));
    }

    private static LayoutCell seat(int row, int col, String number) {
        return new LayoutCell(row, col, CellType.SEAT, number, 1, 1);
    }
}
