package deachanPJ.deachan.domain.course.application.usecase;

import deachanPJ.deachan.domain.course.domain.model.Subject;
import deachanPJ.deachan.domain.course.domain.model.SubjectSummary;

import java.util.List;

public interface SubjectUseCase {

    Subject register(Long academyId, String name);

    List<SubjectSummary> findAll(Long academyId);

    /** 없으면 SUBJECT_NOT_FOUND, 지금 이름이나 다른 과목 이름이면 SUBJECT_NAME_DUPLICATED */
    Subject rename(Long academyId, Long subjectId, String name);

    /** 없으면 SUBJECT_NOT_FOUND, 수업명이 남아 있으면 SUBJECT_HAS_COURSES */
    void delete(Long academyId, Long subjectId);
}
