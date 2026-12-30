package deachanPJ.deachan.domain.classroom.application.usecase;

import deachanPJ.deachan.domain.classroom.domain.model.Classroom;
import deachanPJ.deachan.domain.classroom.domain.model.SeatTemplate;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;

/** 강의실과 기본 템플릿, 그 최신 버전 */
public record ClassroomDetail(Classroom classroom, SeatTemplate template, TemplateVersion version) {
}
