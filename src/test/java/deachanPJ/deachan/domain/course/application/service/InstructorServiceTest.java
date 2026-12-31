package deachanPJ.deachan.domain.course.application.service;

import deachanPJ.deachan.domain.course.domain.exception.InstructorErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import deachanPJ.deachan.domain.course.domain.repository.InstructorRepository;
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
class InstructorServiceTest {

    static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 10, 0);
    static final long ACADEMY_ID = 7L;

    @Mock
    InstructorRepository instructorRepository;

    InstructorService service;

    @BeforeEach
    void setUp() {
        service = new InstructorService(instructorRepository, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
    }

    @Test
    @DisplayName("등록하면 학원 ID를 붙여 저장하고 저장 결과를 돌려준다")
    void register_saves() {
        Instructor saved = new Instructor(1L, ACADEMY_ID, "신영균");
        given(instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균"))).willReturn(saved);

        assertThat(service.register(ACADEMY_ID, "신영균")).isEqualTo(saved);
    }

    @Test
    @DisplayName("같은 학원에 같은 이름이 있으면 저장소의 409를 그대로 돌려준다")
    void register_duplicated_conflict() {
        given(instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균")))
                .willThrow(new ConflictException(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED));

        assertThatThrownBy(() -> service.register(ACADEMY_ID, "신영균"))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED);
                    assertThat(e.getMessage()).isEqualTo("이미 등록된 강사입니다");
                });
    }

    @Test
    @DisplayName("목록은 저장소 결과를 그대로 돌려준다")
    void findAll_returnsSummaries() {
        List<InstructorSummary> summaries = List.of(new InstructorSummary(1L, "신영균", 2));
        given(instructorRepository.findSummaries(ACADEMY_ID)).willReturn(summaries);

        assertThat(service.findAll(ACADEMY_ID)).isEqualTo(summaries);
    }

    @Test
    @DisplayName("이름을 바꾸면 잠그고 읽은 뒤 새 이름으로 저장한다")
    void rename_saves() {
        Instructor renamed = new Instructor(3L, ACADEMY_ID, "김철수");
        given(instructorRepository.findByIdForUpdate(ACADEMY_ID, 3L))
                .willReturn(Optional.of(new Instructor(3L, ACADEMY_ID, "신영균")));
        given(instructorRepository.save(renamed)).willReturn(renamed);

        assertThat(service.rename(ACADEMY_ID, 3L, "김철수")).isEqualTo(renamed);
    }

    @Test
    @DisplayName("없는 강사(다른 학원·삭제 포함)의 이름을 바꾸면 404다")
    void rename_notFound() {
        given(instructorRepository.findByIdForUpdate(ACADEMY_ID, 99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.rename(ACADEMY_ID, 99L, "김철수"))
                .isInstanceOfSatisfying(NotFoundException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(InstructorErrorCode.INSTRUCTOR_NOT_FOUND));
        verify(instructorRepository, never()).save(any());
    }

    @Test
    @DisplayName("지금 이름 그대로 바꾸면 저장하지 않고 409 '중복된 이름으로 변경할 수 없습니다'다")
    void rename_sameName_conflict() {
        given(instructorRepository.findByIdForUpdate(ACADEMY_ID, 3L))
                .willReturn(Optional.of(new Instructor(3L, ACADEMY_ID, "신영균")));

        assertThatThrownBy(() -> service.rename(ACADEMY_ID, 3L, "신영균"))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED);
                    assertThat(e.getMessage()).isEqualTo("중복된 이름으로 변경할 수 없습니다");
                });
        verify(instructorRepository, never()).save(any());
    }

    @Test
    @DisplayName("다른 강사 이름으로 바꾸면 저장소의 409를 그대로 돌려준다")
    void rename_otherName_conflict() {
        given(instructorRepository.findByIdForUpdate(ACADEMY_ID, 3L))
                .willReturn(Optional.of(new Instructor(3L, ACADEMY_ID, "신영균")));
        given(instructorRepository.save(new Instructor(3L, ACADEMY_ID, "김철수")))
                .willThrow(new ConflictException(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED));

        assertThatThrownBy(() -> service.rename(ACADEMY_ID, 3L, "김철수"))
                .isInstanceOfSatisfying(ConflictException.class, e ->
                        assertThat(e.getMessage()).isEqualTo("이미 등록된 강사입니다"));
    }

    @Test
    @DisplayName("쓰는 수업명이 없으면 지금 시각으로 삭제한다")
    void delete_softDeletes() {
        given(instructorRepository.findByIdForUpdate(ACADEMY_ID, 3L))
                .willReturn(Optional.of(new Instructor(3L, ACADEMY_ID, "신영균")));
        given(instructorRepository.countActiveCourses(ACADEMY_ID, 3L)).willReturn(0L);

        service.delete(ACADEMY_ID, 3L);

        verify(instructorRepository).delete(ACADEMY_ID, 3L, NOW);
    }

    @Test
    @DisplayName("쓰는 수업명이 있으면 지우지 않고 409 INSTRUCTOR_IN_USE와 수업명 수를 알려준다")
    void delete_inUse_conflict() {
        given(instructorRepository.findByIdForUpdate(ACADEMY_ID, 3L))
                .willReturn(Optional.of(new Instructor(3L, ACADEMY_ID, "신영균")));
        given(instructorRepository.countActiveCourses(ACADEMY_ID, 3L)).willReturn(2L);

        assertThatThrownBy(() -> service.delete(ACADEMY_ID, 3L))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(InstructorErrorCode.INSTRUCTOR_IN_USE);
                    assertThat(e.getMessage())
                            .isEqualTo("이 강사를 쓰는 수업명 2개가 있습니다. 수업명의 강사를 먼저 바꿔 주세요");
                });
        verify(instructorRepository, never()).delete(anyLong(), anyLong(), any());
    }

    @Test
    @DisplayName("없는 강사를 지우면 404이고 수업명 수는 세지 않는다")
    void delete_notFound() {
        given(instructorRepository.findByIdForUpdate(ACADEMY_ID, 99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(ACADEMY_ID, 99L)).isInstanceOf(NotFoundException.class);
        verify(instructorRepository, never()).countActiveCourses(anyLong(), anyLong());
    }
}
