package deachanPJ.deachan.domain.course.application.usecase;

import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;

import java.util.List;

public interface InstructorUseCase {

    /** 같은 학원에 삭제되지 않은 같은 이름이 있으면 INSTRUCTOR_NAME_DUPLICATED */
    Instructor register(Long academyId, String name);

    List<InstructorSummary> findAll(Long academyId);

    /** 없으면 INSTRUCTOR_NOT_FOUND, 지금 이름이나 다른 강사 이름이면 INSTRUCTOR_NAME_DUPLICATED */
    Instructor rename(Long academyId, Long instructorId, String name);

    /** 없으면 INSTRUCTOR_NOT_FOUND, 이 강사를 쓰는 수업명이 남아 있으면 INSTRUCTOR_IN_USE */
    void delete(Long academyId, Long instructorId);
}
