package deachanPJ.deachan.domain.classroom.application.usecase;

import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;

public interface TemplateVersionUseCase {

    /** 없으면 LAYOUT_NOT_FOUND. 지난 회차도 보여야 하므로 삭제된 강의실의 배치도 조회 */
    TemplateVersion getLayout(Long academyId, Long templateVersionId);

    /** 회차 등록용. 강의실의 최신 버전과 좌석 번호별 좌석 ID. 강의실이 없으면 CLASSROOM_NOT_FOUND */
    LatestTemplateVersion getLatest(Long academyId, Long classroomId);
}
