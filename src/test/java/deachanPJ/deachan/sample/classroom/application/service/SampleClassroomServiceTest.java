package deachanPJ.deachan.sample.classroom.application.service;

import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.sample.classroom.application.usecase.SampleClassroomCreatedEvent;
import deachanPJ.deachan.sample.classroom.domain.exception.SampleClassroomErrorCode;
import deachanPJ.deachan.sample.classroom.domain.model.SampleClassroom;
import deachanPJ.deachan.sample.classroom.domain.repository.SampleClassroomRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 서비스 단위 테스트 예시. Spring 없이 포트를 mock으로 바꾸고 학원 ID는 숫자로 넣는다. */
@ExtendWith(MockitoExtension.class)
class SampleClassroomServiceTest {

    @Mock
    SampleClassroomRepository classroomRepository;

    @Mock
    ApplicationEventPublisher eventPublisher;

    @InjectMocks
    SampleClassroomService service;

    @Test
    @DisplayName("내 학원에서 찾지 못하면 404 예외를 던지고 저장하지 않는다")
    void otherAcademyIsNotFound() {
        given(classroomRepository.findById(7L, 801L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.rename(7L, 801L, "새 이름"))
                .isInstanceOfSatisfying(NotFoundException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(SampleClassroomErrorCode.SAMPLE_CLASSROOM_NOT_FOUND));
        verify(classroomRepository, never()).save(any());
    }

    @Test
    @DisplayName("만들면 받은 학원으로 저장하고 이벤트를 낸다")
    void createsInGivenAcademy() {
        given(classroomRepository.save(new SampleClassroom(null, 7L, "A")))
                .willReturn(new SampleClassroom(1L, 7L, "A"));

        assertThat(service.create(7L, "A").id()).isEqualTo(1L);
        verify(eventPublisher).publishEvent(new SampleClassroomCreatedEvent(1L));
    }
}
