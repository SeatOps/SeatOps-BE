package deachanPJ.deachan.domain.classroom.application.service;

import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomUseCase;
import deachanPJ.deachan.domain.classroom.application.usecase.LatestTemplateVersion;
import deachanPJ.deachan.domain.classroom.application.usecase.TemplateVersionUseCase;
import deachanPJ.deachan.domain.classroom.domain.exception.ClassroomErrorCode;
import deachanPJ.deachan.domain.classroom.domain.model.Seat;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;
import deachanPJ.deachan.domain.classroom.domain.repository.TemplateVersionRepository;
import deachanPJ.deachan.global.error.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class TemplateVersionService implements TemplateVersionUseCase {

    private final ClassroomUseCase classroomUseCase;
    private final TemplateVersionRepository templateVersionRepository;

    @Override
    @Transactional(readOnly = true)
    public TemplateVersion getLayout(Long academyId, Long templateVersionId) {
        return templateVersionRepository.findById(academyId, templateVersionId)
                .orElseThrow(() -> new NotFoundException(ClassroomErrorCode.LAYOUT_NOT_FOUND));
    }

    @Override
    @Transactional(readOnly = true)
    public LatestTemplateVersion getLatest(Long academyId, Long classroomId) {
        TemplateVersion latest = classroomUseCase.get(academyId, classroomId).version();

        // 좌석 번호 중복 규칙과 같게 대소문자 무시
        Map<String, Long> seatIdsByNumber = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Seat seat : latest.seats()) {
            seatIdsByNumber.put(seat.seatNumber(), seat.id());
        }
        return new LatestTemplateVersion(latest.id(), Collections.unmodifiableMap(seatIdsByNumber));
    }
}
