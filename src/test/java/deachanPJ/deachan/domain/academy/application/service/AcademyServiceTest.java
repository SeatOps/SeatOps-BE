package deachanPJ.deachan.domain.academy.application.service;

import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySort;
import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.domain.academy.domain.model.AcademySummary;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import deachanPJ.deachan.global.error.ConflictException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AcademyServiceTest {

    @Mock
    AcademyRepository academyRepository;

    @InjectMocks
    AcademyService service;

    @Test
    @DisplayName("등록하면 운영 중 상태로 저장하고 저장 결과를 돌려준다")
    void register_savesActiveAcademy() {
        Academy saved = new Academy(1L, "시대원 영통", AcademyStatus.ACTIVE);
        given(academyRepository.existsByName("시대원 영통")).willReturn(false);
        given(academyRepository.save(new Academy(null, "시대원 영통", AcademyStatus.ACTIVE))).willReturn(saved);

        assertThat(service.register("시대원 영통")).isEqualTo(saved);
    }

    @Test
    @DisplayName("이미 있는 이름이면 409 예외를 던지고 저장하지 않는다")
    void register_duplicatedName_conflict() {
        given(academyRepository.existsByName("시대원 영통")).willReturn(true);

        assertThatThrownBy(() -> service.register("시대원 영통"))
                .isInstanceOfSatisfying(ConflictException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(AcademyErrorCode.ACADEMY_NAME_DUPLICATED));
        verify(academyRepository, never()).save(any());
    }

    @Test
    @DisplayName("목록은 받은 정렬 기준으로 조회한 결과를 그대로 돌려준다")
    void findAll_returnsSummariesBySort() {
        List<AcademySummary> summaries = List.of(new AcademySummary(
                1L, "시대원 영통", AcademyStatus.ACTIVE, 2, LocalDateTime.of(2026, 12, 1, 9, 0)));
        given(academyRepository.findSummaries(AcademySort.NAME)).willReturn(summaries);

        assertThat(service.findAll(AcademySort.NAME)).isEqualTo(summaries);
    }

    @Test
    @DisplayName("있는 학원은 그대로 돌려준다")
    void get_returnsAcademy() {
        Academy academy = new Academy(1L, "시대원 영통", AcademyStatus.ACTIVE);
        given(academyRepository.findById(1L)).willReturn(java.util.Optional.of(academy));

        assertThat(service.get(1L)).isEqualTo(academy);
    }

    @Test
    @DisplayName("없는 학원은 ACADEMY_NOT_FOUND다")
    void get_throws_whenMissing() {
        given(academyRepository.findById(1L)).willReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.get(1L))
                .isInstanceOfSatisfying(deachanPJ.deachan.global.error.NotFoundException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(AcademyErrorCode.ACADEMY_NOT_FOUND));
    }
}
