package deachanPJ.deachan.domain.classroom.application.service;

import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomDetail;
import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomUseCase;
import deachanPJ.deachan.domain.classroom.application.usecase.LatestTemplateVersion;
import deachanPJ.deachan.domain.classroom.domain.exception.ClassroomErrorCode;
import deachanPJ.deachan.domain.classroom.domain.model.Classroom;
import deachanPJ.deachan.domain.classroom.domain.model.Seat;
import deachanPJ.deachan.domain.classroom.domain.model.SeatLayout;
import deachanPJ.deachan.domain.classroom.domain.model.SeatTemplate;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;
import deachanPJ.deachan.domain.classroom.domain.repository.TemplateVersionRepository;
import deachanPJ.deachan.global.error.NotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class TemplateVersionServiceTest {

    private static final Long ACADEMY_ID = 7L;

    @Mock
    ClassroomUseCase classroomUseCase;
    @Mock
    TemplateVersionRepository templateVersionRepository;
    @InjectMocks
    TemplateVersionService templateVersionService;

    @Test
    @DisplayName("없거나 다른 학원의 버전이면 LAYOUT_NOT_FOUND다")
    void getLayout_404() {
        given(templateVersionRepository.findById(ACADEMY_ID, 99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> templateVersionService.getLayout(ACADEMY_ID, 99L))
                .isInstanceOf(NotFoundException.class)
                .extracting("errorCode").isEqualTo(ClassroomErrorCode.LAYOUT_NOT_FOUND);
    }

    @Test
    @DisplayName("최신 버전의 좌석 ID를 좌석 번호로 찾고 대소문자는 구분하지 않는다")
    void getLatest_mapsSeatIdsByNumber() {
        TemplateVersion version = new TemplateVersion(77L, ACADEMY_ID, 5L, 3, new SeatLayout(3, 3, List.of()),
                List.of(new Seat(5001L, "1", 1, 1), new Seat(5002L, "A1", 1, 2)));
        given(classroomUseCase.get(ACADEMY_ID, 2L)).willReturn(new ClassroomDetail(
                new Classroom(2L, ACADEMY_ID, "601호"),
                new SeatTemplate(5L, ACADEMY_ID, 2L, "601호", true, 0L, null), version));

        LatestTemplateVersion latest = templateVersionService.getLatest(ACADEMY_ID, 2L);

        assertThat(latest.templateVersionId()).isEqualTo(77L);
        assertThat(latest.seatIdsByNumber()).containsExactlyInAnyOrderEntriesOf(Map.of("1", 5001L, "A1", 5002L));
        assertThat(latest.seatIdsByNumber().get("a1")).isEqualTo(5002L);
    }

    @Test
    @DisplayName("강의실이 없으면 CLASSROOM_NOT_FOUND를 그대로 알린다")
    void getLatest_404() {
        given(classroomUseCase.get(ACADEMY_ID, 99L))
                .willThrow(new NotFoundException(ClassroomErrorCode.CLASSROOM_NOT_FOUND));

        assertThatThrownBy(() -> templateVersionService.getLatest(ACADEMY_ID, 99L))
                .extracting("errorCode").isEqualTo(ClassroomErrorCode.CLASSROOM_NOT_FOUND);
    }
}
