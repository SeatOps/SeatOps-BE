package deachanPJ.deachan.sample.classroom.domain.repository;

import deachanPJ.deachan.sample.classroom.domain.model.SampleClassroom;

import java.util.Optional;

/** 조회는 항상 academyId를 받는다. 저장은 도메인 객체가 academyId를 들고 있다. */
public interface SampleClassroomRepository {

    Optional<SampleClassroom> findById(Long academyId, Long classroomId);

    SampleClassroom save(SampleClassroom classroom);
}
