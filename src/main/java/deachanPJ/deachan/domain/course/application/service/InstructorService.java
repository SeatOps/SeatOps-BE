package deachanPJ.deachan.domain.course.application.service;

import deachanPJ.deachan.domain.course.application.usecase.InstructorUseCase;
import deachanPJ.deachan.domain.course.domain.exception.InstructorErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import deachanPJ.deachan.domain.course.domain.repository.InstructorRepository;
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
public class InstructorService implements InstructorUseCase {

    private final InstructorRepository instructorRepository;
    private final Clock clock;

    @Override
    @Transactional
    public Instructor register(Long academyId, String name) {
        // 이름 중복은 미리 조회하지 않고 DB 유니크 인덱스가 판단한다 (동시 등록도 한쪽만 성공)
        Instructor instructor = instructorRepository.save(Instructor.create(academyId, name));
        log.info("event=instructor_created instructorId={}", instructor.id());
        return instructor;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InstructorSummary> findAll(Long academyId) {
        return instructorRepository.findSummaries(academyId);
    }

    @Override
    @Transactional
    public Instructor rename(Long academyId, Long instructorId, String name) {
        // 잠그고 읽어 삭제와 겹치지 않게 한다. 잠그지 않으면 이름 저장이 이미 커밋된 삭제(deleted_at)를 NULL로 되돌린다
        Instructor instructor = instructorRepository.findByIdForUpdate(academyId, instructorId)
                .orElseThrow(() -> new NotFoundException(InstructorErrorCode.INSTRUCTOR_NOT_FOUND));
        if (instructor.hasName(name)) {
            throw new ConflictException(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED,
                    InstructorErrorCode.SAME_NAME_MESSAGE, Map.of());
        }
        Instructor renamed = instructorRepository.save(new Instructor(instructorId, academyId, name));
        log.info("event=instructor_renamed instructorId={}", instructorId);
        return renamed;
    }

    @Override
    @Transactional
    public void delete(Long academyId, Long instructorId) {
        instructorRepository.findByIdForUpdate(academyId, instructorId)
                .orElseThrow(() -> new NotFoundException(InstructorErrorCode.INSTRUCTOR_NOT_FOUND));
        long courseCount = instructorRepository.countActiveCourses(academyId, instructorId);
        if (courseCount > 0) {
            throw new ConflictException(InstructorErrorCode.INSTRUCTOR_IN_USE,
                    InstructorErrorCode.inUseMessage(courseCount), Map.of());
        }
        instructorRepository.delete(academyId, instructorId, LocalDateTime.now(clock));
        log.info("event=instructor_deleted instructorId={}", instructorId);
    }
}
