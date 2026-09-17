package deachanPJ.deachan.domain.classroom.service;

import deachanPJ.deachan.domain.classroom.dto.request.InstructorRequest;
import deachanPJ.deachan.domain.classroom.dto.response.instructor.InstructorDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.instructor.InstructorResponse;
import deachanPJ.deachan.domain.classroom.entity.Instructor;
import deachanPJ.deachan.domain.classroom.repository.InstructorRepository;
import deachanPJ.deachan.domain.classroom.repository.LectureRepository;
import deachanPJ.deachan.domain.classroom.repository.ReservationRepository;
import deachanPJ.deachan.domain.user.entity.UserEntity;
import deachanPJ.deachan.domain.user.entity.enums.UserRoleType;
import deachanPJ.deachan.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InstructorService {

    private final InstructorRepository instructorRepository;
    private final UserRepository userRepository;
    private final LectureRepository lectureRepository;
    private final ReservationRepository reservationRepository;

    // 강사 등록
    @Transactional
    public InstructorResponse createInstructor(String username, InstructorRequest request) {

        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));
        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");

        }

        // 중복 체크
        if (instructorRepository.existsByName(request.name())) {
            throw new IllegalArgumentException("이미 등록된 강사 이름입니다.");
        }

        Instructor instructor = Instructor.builder()
                .name(request.name())
                .build();

        Instructor saved = instructorRepository.save(instructor);

        log.info("[Instructor] 등록 완료 - ID: {}, Name: {}", saved.getId(), saved.getName());

        return InstructorResponse.from(saved, "강사 등록이 완료됐습니다.");
    }

    //강사 전체 조회
    @Transactional(readOnly = true)
    public List<InstructorResponse> getAllInstructors(String username) {

        // 1. 관리자 권한 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 2. 전체 강사 조회 후 DTO로 변환
        return instructorRepository.findAll().stream()
                .map(instructor-> InstructorResponse.from(instructor, "강사 조회 완료"))
                .toList();
    }

    //강사 삭제
    @Transactional
    public InstructorDeleteResponse deleteInstructor(String username, Long instructorId) {

        // 관리자 권한 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 2. 강사 존재 여부 확인
        Instructor instructor = instructorRepository.findById(instructorId)
                .orElseThrow(() -> new IllegalArgumentException("강사를 찾을 수 없습니다."));

        // 해당 강사의 모든 강의를 찾고, 그 강의들에 예약이 하나라도 있는지 확인합니다.
        boolean hasReservation = lectureRepository.findByInstructorId(instructorId).stream()
                .anyMatch(lecture -> reservationRepository.countByLectureId(lecture.getId()) > 0);

        if (hasReservation) {
            log.warn("[Instructor] 삭제 실패 (예약 존재) - ID: {}, Name: {}", instructorId, instructor.getName());
            throw new IllegalStateException("해당 강사이름이 등록된 강의가 존재하여 삭제할 수 없습니다.");
        }

        Long deletedId = instructor.getId();
        String deletedName = instructor.getName();

        instructorRepository.delete(instructor);

        log.info("[Instructor] 삭제 완료 - ID: {}, Name: {}", deletedId, deletedName);

        return InstructorDeleteResponse.of(deletedId, "강사 삭제 완료");
    }

    //강사 이름 수정
    @Transactional
    public InstructorResponse updateInstructor(String username, Long instructorId, String newName) {

        // 관리자 권한 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 강사 조회
        Instructor instructor = instructorRepository.findById(instructorId)
                .orElseThrow(() -> new IllegalArgumentException("강사를 찾을 수 없습니다."));

        // 예약 존재 여부 체크
        boolean hasReservation = lectureRepository.findByInstructorId(instructorId).stream()
                .anyMatch(lecture -> reservationRepository.countByLectureId(lecture.getId()) > 0);

        if (hasReservation) {
            log.warn("[Instructor] 수정 실패 (예약 존재) - ID: {}, Name: {}", instructorId, instructor.getName());
            throw new IllegalStateException("해당 강사가 강의에 등록되어 있어 이름을 수정할 수 없습니다.");
        }

        String oldName = instructor.getName();

        // 본인 이름 제외 중복 체크 로직
        // 입력받은 새 이름이 현재 이름과 다른 경우(이름을 수정하려는 경우)에만 중복 검사를 실행합니다.
        if (!instructor.getName().equals(newName)) {
            if (instructorRepository.existsByName(newName)) {
                throw new IllegalArgumentException("이미 존재하는 강사 이름입니다.");
            }
        }

        // 이름 변경
        instructor.updateName(newName);

        log.info("[Instructor] 수정 완료 - ID: {}, OldName: {}, NewName: {}", instructorId, oldName, newName);

        // 응답 DTO로 변환
        return InstructorResponse.from(instructor, "강사 이름 수정 완료.");
    }

}
