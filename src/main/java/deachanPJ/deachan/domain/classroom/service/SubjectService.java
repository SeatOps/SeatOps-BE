package deachanPJ.deachan.domain.classroom.service;

import deachanPJ.deachan.domain.classroom.dto.request.SubjectRequest;
import deachanPJ.deachan.domain.classroom.dto.response.subject.SubjectDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.subject.SubjectResponse;
import deachanPJ.deachan.domain.classroom.entity.Subject;
import deachanPJ.deachan.domain.classroom.repository.LectureRepository;
import deachanPJ.deachan.domain.classroom.repository.ReservationRepository;
import deachanPJ.deachan.domain.classroom.repository.SubjectRepository;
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
public class SubjectService {

    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final LectureRepository lectureRepository;
    private final ReservationRepository reservationRepository;

    @Transactional
    public SubjectResponse createSubject(String username, SubjectRequest request) {

        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 과목명 중복 체크
        if (subjectRepository.existsByName(request.name())) {
            throw new IllegalArgumentException("이미 존재하는 과목명입니다.");
        }

        Subject subject = Subject.builder()
                .name(request.name())
                .build();

        Subject saved = subjectRepository.save(subject);

        log.info("[Subject] 과목 생성 완료 - ID: {}, Name: {}", saved.getId(), saved.getName());

        return SubjectResponse.from(saved, "과목 생성 완료");


    }

    //과목 전체 조회
    @Transactional(readOnly = true)
    public List<SubjectResponse> getAllSubjects(String username) {

        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        return subjectRepository.findAll().stream()
                .map(subject -> SubjectResponse.from(subject, "과목 전체 조회 완료"))
                .toList();
    }

    //과목 수정
    @Transactional
    public SubjectResponse updateSubject(String username, Long subjectId, String newName) {

        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new IllegalArgumentException("과목을 찾을 수 없습니다."));

        // 해당 과목이 포함된 모든 강의를 찾고, 그 강의들에 예약이 있는지 확인
        boolean hasReservation = lectureRepository.findBySubjectId(subjectId).stream()
                .anyMatch(lecture -> reservationRepository.countByLectureId(lecture.getId()) > 0);

        if (hasReservation) {
            log.warn("[Subject] 수정 실패 (예약 존재) - ID: {}, Name: {}", subjectId, subject.getName());
            throw new IllegalStateException("해당 과목으로 등록된 예약이 존재하여 수정할 수 없습니다.");
        }

        // 과목명 중복 체크
        if (!subject.getName().equals(newName) && subjectRepository.existsByName(newName)) {
            throw new IllegalArgumentException("이미 존재하는 과목명입니다.");
        }

        String oldName = subject.getName();
        subject.updateName(newName);

        log.info("[Subject] 과목 수정 완료 - ID: {}, OldName: {}, NewName: {}", subjectId, oldName, newName);

        return SubjectResponse.from(subject, "과목명 수정 완료");
    }

    //과목 삭제
    @Transactional
    public SubjectDeleteResponse deleteSubject(String username, Long subjectId) {

        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new IllegalArgumentException("과목을 찾을 수 없습니다."));

        // 예약 존재 여부 체크
        boolean hasReservation = lectureRepository.findBySubjectId(subjectId).stream()
                .anyMatch(lecture -> reservationRepository.countByLectureId(lecture.getId()) > 0);

        if (hasReservation) {
            log.warn("[Subject] 삭제 실패 (예약 존재) - ID: {}, Name: {}", subjectId, subject.getName());
            throw new IllegalStateException("해당 과목으로 등록된 예약이 존재하여 삭제할 수 없습니다.");
        }

        Long deletedId = subject.getId();
        String deletedName = subject.getName(); // 로그용

        // 삭제 수행
        subjectRepository.delete(subject);

        log.info("[Subject] 과목 삭제 완료 - ID: {}, Name: {}", deletedId, deletedName);

        // 응답 반환
        return SubjectDeleteResponse.of(deletedId, "과목 삭제 완료");
    }



}

