package deachanPJ.deachan.domain.classroom.domain.repository;

import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;

import java.util.Optional;

public interface TemplateVersionRepository {

    /** 버전과 좌석을 함께 저장하고 ID를 채워 반환 */
    TemplateVersion save(TemplateVersion version);

    /** 강의실이 삭제됐어도 조회 */
    Optional<TemplateVersion> findById(Long academyId, Long templateVersionId);

    Optional<TemplateVersion> findLatest(Long academyId, Long seatTemplateId);
}
