package deachanPJ.deachan.domain.course.application.service;

import deachanPJ.deachan.domain.course.application.usecase.InstructorUseCase;
import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import deachanPJ.deachan.domain.course.domain.repository.InstructorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InstructorService implements InstructorUseCase {

    private final InstructorRepository instructorRepository;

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
}
