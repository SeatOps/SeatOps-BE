package deachanPJ.deachan.domain.course.application.usecase;

import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;

import java.util.List;

public interface InstructorUseCase {

    /** 같은 학원에 삭제되지 않은 같은 이름이 있으면 INSTRUCTOR_NAME_DUPLICATED */
    Instructor register(Long academyId, String name);

    List<InstructorSummary> findAll(Long academyId);
}
