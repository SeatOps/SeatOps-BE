package deachanPJ.deachan.domain.classroom.domain.repository;

import deachanPJ.deachan.domain.classroom.domain.model.SeatTemplate;

import java.util.Optional;

public interface SeatTemplateRepository {

    SeatTemplate save(SeatTemplate template);

    /** 강의실의 기본 템플릿. 삭제된 템플릿 제외 */
    Optional<SeatTemplate> findDefault(Long academyId, Long classroomId);
}
