package deachanPJ.deachan.domain.auth.application.service;

import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import deachanPJ.deachan.domain.auth.application.usecase.AcademySwitchResult;
import deachanPJ.deachan.domain.auth.application.usecase.AcademySwitchUseCase;
import deachanPJ.deachan.domain.auth.domain.model.AuthTokenPolicy;
import deachanPJ.deachan.domain.auth.domain.repository.TokenPort;
import deachanPJ.deachan.global.error.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AcademySwitchService implements AcademySwitchUseCase {

    private final AcademyRepository academyRepository;
    private final TokenPort tokenPort;

    /** 정지된 학원도 조회할 수 있게 전환은 막지 않는다. 쓰기는 공통 상태 확인이 403으로 막는다. */
    @Override
    public AcademySwitchResult switchTo(Long superAdminId, Long academyId) {
        if (academyRepository.findById(academyId).isEmpty()) {
            throw new NotFoundException(AcademyErrorCode.ACADEMY_NOT_FOUND);
        }
        String accessToken = tokenPort.issueSwitchToken(superAdminId, academyId);
        log.info("event=academy_switched targetAcademyId={}", academyId);
        return new AcademySwitchResult(accessToken, academyId, AuthTokenPolicy.SWITCH_TTL);
    }
}
