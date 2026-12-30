package deachanPJ.deachan.domain.classroom.application.service;

import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomDetail;
import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomUseCase;
import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomCommand;
import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomResult;
import deachanPJ.deachan.domain.classroom.domain.exception.ClassroomErrorCode;
import deachanPJ.deachan.domain.classroom.domain.model.Classroom;
import deachanPJ.deachan.domain.classroom.domain.model.ClassroomSummary;
import deachanPJ.deachan.domain.classroom.domain.model.SeatTemplate;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;
import deachanPJ.deachan.domain.classroom.domain.repository.ClassroomRepository;
import deachanPJ.deachan.domain.classroom.domain.repository.SeatTemplateRepository;
import deachanPJ.deachan.domain.classroom.domain.repository.TemplateVersionRepository;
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
public class ClassroomService implements ClassroomUseCase {

    private final ClassroomRepository classroomRepository;
    private final SeatTemplateRepository seatTemplateRepository;
    private final TemplateVersionRepository templateVersionRepository;

    /** 강의실 → 기본 템플릿 → 버전 1과 좌석 순서로 저장. 하나라도 실패하면 모두 취소 */
    @Override
    @Transactional
    public CreateClassroomResult create(CreateClassroomCommand command) {
        command.layout().validate();
        Long academyId = command.academyId();
        if (classroomRepository.existsByName(academyId, command.name())) {
            throw new ConflictException(ClassroomErrorCode.CLASSROOM_NAME_DUPLICATED);
        }

        Classroom classroom = classroomRepository.save(new Classroom(null, academyId, command.name()));
        SeatTemplate template = seatTemplateRepository.save(
                SeatTemplate.defaultOf(academyId, classroom.id(), classroom.name()));
        TemplateVersion version = templateVersionRepository.save(
                TemplateVersion.first(academyId, template.id(), command.layout()));

        log.info("event=classroom_created classroomId={}", classroom.id());
        return new CreateClassroomResult(
                classroom.id(), template.id(), version.versionNo(), version.seats().size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClassroomSummary> findAll(Long academyId) {
        return classroomRepository.findSummaries(academyId);
    }

    @Override
    @Transactional(readOnly = true)
    public ClassroomDetail get(Long academyId, Long classroomId) {
        Classroom classroom = classroomRepository.findById(academyId, classroomId)
                .orElseThrow(this::classroomNotFound);
        SeatTemplate template = seatTemplateRepository.findDefault(academyId, classroomId)
                .orElseThrow(this::classroomNotFound);
        TemplateVersion version = templateVersionRepository.findLatest(academyId, template.id())
                .orElseThrow(this::classroomNotFound);
        return new ClassroomDetail(classroom, template, version);
    }

    private NotFoundException classroomNotFound() {
        return new NotFoundException(ClassroomErrorCode.CLASSROOM_NOT_FOUND);
    }
}
