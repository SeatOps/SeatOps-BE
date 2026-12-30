package deachanPJ.deachan.domain.course.application.service;

import deachanPJ.deachan.domain.course.application.usecase.SubjectUseCase;
import deachanPJ.deachan.domain.course.domain.exception.SubjectErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Subject;
import deachanPJ.deachan.domain.course.domain.model.SubjectSummary;
import deachanPJ.deachan.domain.course.domain.repository.SubjectRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubjectService implements SubjectUseCase {

    private final SubjectRepository subjectRepository;
    private final Clock clock;

    @Override
    @Transactional
    public Subject register(Long academyId, String name) {
        Subject subject = subjectRepository.save(Subject.create(academyId, name));
        log.info("event=subject_created subjectId={}", subject.id());
        return subject;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubjectSummary> findAll(Long academyId) {
        return subjectRepository.findSummaries(academyId);
    }

    @Override
    @Transactional
    public Subject rename(Long academyId, Long subjectId, String name) {
        // 잠그고 읽어 삭제와 겹치지 않게 한다. 잠그지 않으면 이름 저장이 이미 커밋된 삭제(deleted_at)를 NULL로 되돌린다
        Subject subject = subjectRepository.findByIdForUpdate(academyId, subjectId)
                .orElseThrow(() -> new NotFoundException(SubjectErrorCode.SUBJECT_NOT_FOUND));
        if (subject.hasName(name)) {
            throw new ConflictException(SubjectErrorCode.SUBJECT_NAME_DUPLICATED,
                    SubjectErrorCode.SAME_NAME_MESSAGE, Map.of());
        }
        Subject renamed = subjectRepository.save(new Subject(subjectId, academyId, name));
        log.info("event=subject_renamed subjectId={}", subjectId);
        return renamed;
    }

    @Override
    @Transactional
    public void delete(Long academyId, Long subjectId) {
        subjectRepository.findByIdForUpdate(academyId, subjectId)
                .orElseThrow(() -> new NotFoundException(SubjectErrorCode.SUBJECT_NOT_FOUND));
        long courseCount = subjectRepository.countActiveCourses(academyId, subjectId);
        if (courseCount > 0) {
            throw new ConflictException(SubjectErrorCode.SUBJECT_HAS_COURSES,
                    SubjectErrorCode.hasCoursesMessage(courseCount), Map.of());
        }
        subjectRepository.delete(academyId, subjectId, LocalDateTime.now(clock));
        log.info("event=subject_deleted subjectId={}", subjectId);
    }
}
