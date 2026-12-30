package deachanPJ.deachan.domain.classroom.application.service;

import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomDetail;
import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomCommand;
import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomResult;
import deachanPJ.deachan.domain.classroom.domain.exception.ClassroomErrorCode;
import deachanPJ.deachan.domain.classroom.domain.exception.InvalidLayoutException;
import deachanPJ.deachan.domain.classroom.domain.model.CellType;
import deachanPJ.deachan.domain.classroom.domain.model.Classroom;
import deachanPJ.deachan.domain.classroom.domain.model.LayoutCell;
import deachanPJ.deachan.domain.classroom.domain.model.SeatLayout;
import deachanPJ.deachan.domain.classroom.domain.model.SeatTemplate;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;
import deachanPJ.deachan.domain.classroom.domain.repository.ClassroomRepository;
import deachanPJ.deachan.domain.classroom.domain.repository.SeatTemplateRepository;
import deachanPJ.deachan.domain.classroom.domain.repository.TemplateVersionRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ClassroomServiceTest {

    private static final Long ACADEMY_ID = 7L;

    @Mock
    ClassroomRepository classroomRepository;
    @Mock
    SeatTemplateRepository seatTemplateRepository;
    @Mock
    TemplateVersionRepository templateVersionRepository;
    @InjectMocks
    ClassroomService classroomService;

    @Test
    @DisplayName("강의실, 같은 이름의 기본 템플릿, 버전 1, 좌석을 함께 저장한다")
    void create_savesAll() {
        given(classroomRepository.save(new Classroom(null, ACADEMY_ID, "601호")))
                .willReturn(new Classroom(2L, ACADEMY_ID, "601호"));
        given(seatTemplateRepository.save(SeatTemplate.defaultOf(ACADEMY_ID, 2L, "601호")))
                .willReturn(new SeatTemplate(5L, ACADEMY_ID, 2L, "601호", true, 0L, null));
        given(templateVersionRepository.save(TemplateVersion.first(ACADEMY_ID, 5L, layout())))
                .willAnswer(call -> call.getArgument(0));

        CreateClassroomResult result = classroomService.create(command(layout()));

        assertThat(result).isEqualTo(new CreateClassroomResult(2L, 5L, 1, 2));
    }

    @Test
    @DisplayName("마지막 단계인 버전·좌석 저장이 실패하면 예외를 삼키지 않고 그대로 던진다")
    void create_propagatesVersionSaveFailure() {
        // 예외가 서비스 밖으로 나가야 @Transactional이 앞 단계까지 취소
        RuntimeException failure = new IllegalStateException("좌석 저장 실패");
        given(classroomRepository.save(any())).willReturn(new Classroom(2L, ACADEMY_ID, "601호"));
        given(seatTemplateRepository.save(any()))
                .willReturn(new SeatTemplate(5L, ACADEMY_ID, 2L, "601호", true, 0L, null));
        given(templateVersionRepository.save(any())).willThrow(failure);

        assertThatThrownBy(() -> classroomService.create(command(layout()))).isSameAs(failure);
    }

    @Test
    @DisplayName("이름이 중복이면 409이고 아무것도 저장하지 않는다")
    void create_409_savesNothing() {
        given(classroomRepository.existsByName(ACADEMY_ID, "601호")).willReturn(true);

        assertThatThrownBy(() -> classroomService.create(command(layout())))
                .isInstanceOf(ConflictException.class)
                .extracting("errorCode").isEqualTo(ClassroomErrorCode.CLASSROOM_NAME_DUPLICATED);

        verify(classroomRepository, never()).save(any());
        verifyNoInteractions(seatTemplateRepository, templateVersionRepository);
    }

    @Test
    @DisplayName("배치 규칙에 어긋나면 아무것도 저장하지 않는다")
    void create_invalidLayout_savesNothing() {
        assertThatThrownBy(() -> classroomService.create(command(new SeatLayout(3, 3, List.of()))))
                .isInstanceOf(InvalidLayoutException.class);

        verifyNoInteractions(classroomRepository, seatTemplateRepository, templateVersionRepository);
    }

    @Test
    @DisplayName("상세는 강의실의 기본 템플릿과 그 템플릿의 최신 버전을 찾아 준다")
    void get_findsLatestVersionOfDefaultTemplate() {
        Classroom classroom = new Classroom(2L, ACADEMY_ID, "601호");
        SeatTemplate template = new SeatTemplate(5L, ACADEMY_ID, 2L, "601호", true, 0L, null);
        TemplateVersion version = new TemplateVersion(77L, ACADEMY_ID, 5L, 3, layout(), List.of());
        given(classroomRepository.findById(ACADEMY_ID, 2L)).willReturn(Optional.of(classroom));
        given(seatTemplateRepository.findDefault(ACADEMY_ID, 2L)).willReturn(Optional.of(template));
        given(templateVersionRepository.findLatest(ACADEMY_ID, 5L)).willReturn(Optional.of(version));

        assertThat(classroomService.get(ACADEMY_ID, 2L))
                .isEqualTo(new ClassroomDetail(classroom, template, version));
    }

    @Test
    @DisplayName("없거나 다른 학원의 강의실이면 404다")
    void get_404() {
        given(classroomRepository.findById(ACADEMY_ID, 99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> classroomService.get(ACADEMY_ID, 99L))
                .isInstanceOf(NotFoundException.class)
                .extracting("errorCode").isEqualTo(ClassroomErrorCode.CLASSROOM_NOT_FOUND);
    }

    private static CreateClassroomCommand command(SeatLayout layout) {
        return new CreateClassroomCommand(ACADEMY_ID, "601호", layout);
    }

    private static SeatLayout layout() {
        return new SeatLayout(3, 3, List.of(
                new LayoutCell(1, 1, CellType.SEAT, "1", 1, 1),
                new LayoutCell(1, 2, CellType.AISLE, null, 1, 1),
                new LayoutCell(1, 3, CellType.SEAT, "2", 1, 1)));
    }
}
