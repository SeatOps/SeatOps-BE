package deachanPJ.deachan.domain.academy.application.service;

import deachanPJ.deachan.domain.academy.application.usecase.AcademyUseCase;
import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySort;
import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.domain.academy.domain.model.AcademySummary;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AcademyService implements AcademyUseCase {

    private final AcademyRepository academyRepository;

    @Override
    @Transactional
    public Academy register(String name) {
        if (academyRepository.existsByName(name)) {
            throw new ConflictException(AcademyErrorCode.ACADEMY_NAME_DUPLICATED);
        }
        Academy academy = academyRepository.save(new Academy(null, name, AcademyStatus.ACTIVE));
        log.info("event=academy_created targetAcademyId={}", academy.id());
        return academy;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AcademySummary> findAll(AcademySort sort) {
        return academyRepository.findSummaries(sort);
    }

    @Override
    @Transactional(readOnly = true)
    public Academy get(Long academyId) {
        return academyRepository.findById(academyId)
                .orElseThrow(() -> new NotFoundException(AcademyErrorCode.ACADEMY_NOT_FOUND));
    }
}
