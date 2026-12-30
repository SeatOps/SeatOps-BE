package deachanPJ.deachan.domain.course.application.service;

import deachanPJ.deachan.domain.course.domain.exception.SubjectErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Subject;
import deachanPJ.deachan.domain.course.domain.model.SubjectSummary;
import deachanPJ.deachan.domain.course.domain.repository.SubjectRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SubjectServiceTest {

    static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 10, 0);
    static final long ACADEMY_ID = 7L;

    @Mock
    SubjectRepository subjectRepository;

    SubjectService service;

    @BeforeEach
    void setUp() {
        service = new SubjectService(subjectRepository, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
    }

    @Test
    @DisplayName("등록하면 학원 ID를 붙여 저장하고 저장 결과를 돌려준다")
    void register_saves() {
        Subject saved = new Subject(1L, ACADEMY_ID, "국어");
        given(subjectRepository.save(Subject.create(ACADEMY_ID, "국어"))).willReturn(saved);

        assertThat(service.register(ACADEMY_ID, "국어")).isEqualTo(saved);
    }

    @Test
    @DisplayName("같은 학원에 같은 이름이 있으면 저장소의 409를 그대로 돌려준다")
    void register_duplicated_conflict() {
        given(subjectRepository.save(Subject.create(ACADEMY_ID, "국어")))
                .willThrow(new ConflictException(SubjectErrorCode.SUBJECT_NAME_DUPLICATED));

        assertThatThrownBy(() -> service.register(ACADEMY_ID, "국어"))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(SubjectErrorCode.SUBJECT_NAME_DUPLICATED);
                    assertThat(e.getMessage()).isEqualTo("이미 있는 과목입니다");
                });
    }

    @Test
    @DisplayName("목록은 저장소 결과를 그대로 돌려준다")
    void findAll_returnsSummaries() {
        List<SubjectSummary> summaries = List.of(new SubjectSummary(1L, "국어", 3));
        given(subjectRepository.findSummaries(ACADEMY_ID)).willReturn(summaries);

        assertThat(service.findAll(ACADEMY_ID)).isEqualTo(summaries);
    }

    @Test
    @DisplayName("이름을 바꾸면 새 이름으로 저장한다")
    void rename_saves() {
        given(subjectRepository.findByIdForUpdate(ACADEMY_ID, 1L)).willReturn(Optional.of(new Subject(1L, ACADEMY_ID, "국어")));
        Subject renamed = new Subject(1L, ACADEMY_ID, "문학");
        given(subjectRepository.save(renamed)).willReturn(renamed);

        assertThat(service.rename(ACADEMY_ID, 1L, "문학")).isEqualTo(renamed);
    }

    @Test
    @DisplayName("없거나 다른 학원의 과목을 수정하면 404다")
    void rename_notFound() {
        given(subjectRepository.findByIdForUpdate(ACADEMY_ID, 99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.rename(ACADEMY_ID, 99L, "문학"))
                .isInstanceOfSatisfying(NotFoundException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(SubjectErrorCode.SUBJECT_NOT_FOUND));
    }

    @Test
    @DisplayName("지금 이름 그대로 수정하면 409이고 '중복된 이름으로 변경할 수 없습니다'를 준다")
    void rename_sameName_conflict() {
        given(subjectRepository.findByIdForUpdate(ACADEMY_ID, 1L)).willReturn(Optional.of(new Subject(1L, ACADEMY_ID, "국어")));

        assertThatThrownBy(() -> service.rename(ACADEMY_ID, 1L, "국어"))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(SubjectErrorCode.SUBJECT_NAME_DUPLICATED);
                    assertThat(e.getMessage()).isEqualTo("중복된 이름으로 변경할 수 없습니다");
                });
        verify(subjectRepository, never()).save(any());
    }

    @Test
    @DisplayName("다른 과목과 이름이 같으면 저장소의 409('이미 있는 과목입니다')를 그대로 돌려준다")
    void rename_otherSubjectName_conflict() {
        given(subjectRepository.findByIdForUpdate(ACADEMY_ID, 1L)).willReturn(Optional.of(new Subject(1L, ACADEMY_ID, "국어")));
        given(subjectRepository.save(new Subject(1L, ACADEMY_ID, "수학")))
                .willThrow(new ConflictException(SubjectErrorCode.SUBJECT_NAME_DUPLICATED));

        assertThatThrownBy(() -> service.rename(ACADEMY_ID, 1L, "수학"))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(SubjectErrorCode.SUBJECT_NAME_DUPLICATED);
                    assertThat(e.getMessage()).isEqualTo("이미 있는 과목입니다");
                });
    }

    @Test
    @DisplayName("수업명이 없으면 현재 시각으로 삭제 표시한다")
    void delete_marksDeletedAtNow() {
        given(subjectRepository.findByIdForUpdate(ACADEMY_ID, 1L)).willReturn(Optional.of(new Subject(1L, ACADEMY_ID, "국어")));
        given(subjectRepository.countActiveCourses(ACADEMY_ID, 1L)).willReturn(0L);

        service.delete(ACADEMY_ID, 1L);

        verify(subjectRepository).delete(ACADEMY_ID, 1L, NOW);
    }

    @Test
    @DisplayName("수업명이 남아 있으면 409이고 문구에 개수가 들어가며 삭제하지 않는다")
    void delete_hasCourses_conflict() {
        given(subjectRepository.findByIdForUpdate(ACADEMY_ID, 1L)).willReturn(Optional.of(new Subject(1L, ACADEMY_ID, "국어")));
        given(subjectRepository.countActiveCourses(ACADEMY_ID, 1L)).willReturn(2L);

        assertThatThrownBy(() -> service.delete(ACADEMY_ID, 1L))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(SubjectErrorCode.SUBJECT_HAS_COURSES);
                    assertThat(e.getMessage())
                            .isEqualTo("이 과목에 수업명 2개가 있습니다. 수업명을 먼저 삭제하거나 다른 과목으로 옮겨주세요");
                });
        verify(subjectRepository, never()).delete(anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("없거나 다른 학원의 과목을 삭제하면 404다")
    void delete_notFound() {
        given(subjectRepository.findByIdForUpdate(ACADEMY_ID, 99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(ACADEMY_ID, 99L))
                .isInstanceOfSatisfying(NotFoundException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(SubjectErrorCode.SUBJECT_NOT_FOUND));
        verify(subjectRepository, never()).delete(anyLong(), anyLong(), any());
    }
}
