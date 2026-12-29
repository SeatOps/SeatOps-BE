package deachanPJ.deachan.sample.classroom.application.service;

import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.global.logging.Monitored;
import deachanPJ.deachan.sample.classroom.application.usecase.SampleClassroomCreatedEvent;
import deachanPJ.deachan.sample.classroom.application.usecase.SampleClassroomUseCase;
import deachanPJ.deachan.sample.classroom.domain.exception.SampleClassroomErrorCode;
import deachanPJ.deachan.sample.classroom.domain.model.SampleClassroom;
import deachanPJ.deachan.sample.classroom.domain.repository.SampleClassroomRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SampleClassroomService implements SampleClassroomUseCase {

    private static final Logger log = LoggerFactory.getLogger(SampleClassroomService.class);

    private final SampleClassroomRepository classroomRepository;
    private final ApplicationEventPublisher eventPublisher;

    public SampleClassroomService(
            SampleClassroomRepository classroomRepository, ApplicationEventPublisher eventPublisher) {
        this.classroomRepository = classroomRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional(readOnly = true)
    public SampleClassroom get(Long academyId, Long classroomId) {
        return find(academyId, classroomId);
    }

    @Override
    @Transactional
    @Monitored(name = "sample.classroom.duration", domain = "sample_classroom", action = "create")
    public SampleClassroom create(Long academyId, String name) {
        SampleClassroom saved = classroomRepository.save(SampleClassroom.create(academyId, name));
        eventPublisher.publishEvent(new SampleClassroomCreatedEvent(saved.id()));
        log.info("event=sample_classroom_created classroomId={}", saved.id());
        return saved;
    }

    @Override
    @Transactional
    public SampleClassroom rename(Long academyId, Long classroomId, String name) {
        return classroomRepository.save(find(academyId, classroomId).rename(name));
    }

    /** 없는 ID와 다른 학원 ID를 구분하지 않고 같은 404로 답한다. */
    private SampleClassroom find(Long academyId, Long classroomId) {
        return classroomRepository.findById(academyId, classroomId)
                .orElseThrow(() -> new NotFoundException(SampleClassroomErrorCode.SAMPLE_CLASSROOM_NOT_FOUND));
    }
}
