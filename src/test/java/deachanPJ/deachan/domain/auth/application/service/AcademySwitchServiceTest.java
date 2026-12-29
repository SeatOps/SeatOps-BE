package deachanPJ.deachan.domain.auth.application.service;

import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import deachanPJ.deachan.domain.auth.application.usecase.AcademySwitchResult;
import deachanPJ.deachan.domain.auth.domain.repository.TokenPort;
import deachanPJ.deachan.global.error.NotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AcademySwitchServiceTest {

    @Mock
    AcademyRepository academyRepository;
    @Mock
    TokenPort tokenPort;
    @InjectMocks
    AcademySwitchService service;

    @Test
    @DisplayName("고른 학원이 담긴 30분짜리 토큰을 준다")
    void switches() {
        given(academyRepository.findById(7L))
                .willReturn(Optional.of(new Academy(7L, "시대원 영통", AcademyStatus.ACTIVE)));
        given(tokenPort.issueSwitchToken(1L, 7L)).willReturn("switched");

        assertThat(service.switchTo(1L, 7L))
                .isEqualTo(new AcademySwitchResult("switched", 7L, Duration.ofMinutes(30)));
    }

    @Test
    @DisplayName("없는 학원이면 404이고 토큰을 만들지 않는다")
    void unknownAcademy() {
        given(academyRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.switchTo(1L, 99L))
                .isInstanceOfSatisfying(NotFoundException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(AcademyErrorCode.ACADEMY_NOT_FOUND));
        verifyNoInteractions(tokenPort);
    }
}
