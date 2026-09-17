package deachanPJ.deachan.domain.user.repository;


import deachanPJ.deachan.domain.user.entity.UserEntity;
import deachanPJ.deachan.domain.user.entity.enums.UserRoleType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Boolean existsByUsername(String username);

    // 유저이름으로 조회
    Optional<UserEntity> findByUsername(String username);

    Optional<UserEntity> findByUsernameAndIsLockAndIsSocial(String username, Boolean isLock, Boolean isSocial);

    Optional<UserEntity> findByUsernameAndIsSocial(String username, Boolean social);

    @Transactional
    void deleteByUsername(String username);

    Optional<UserEntity> findByUsernameAndIsLock(String username, Boolean isLock);

    // 출결번호 중복 조회
    Boolean existsByAttendanceNumber(String attendanceNumber);

    // 승인된 유저(True) + 닉네임 검색 + USER 권한 + 페이징
    Page<UserEntity> findByIsApprovedTrueAndNicknameContainingAndRoleType(String nickname, UserRoleType roleType, Pageable pageable);

    // 승인된 유저(True) + USER 권한 + 페이징
    Page<UserEntity> findByIsApprovedTrueAndRoleType(UserRoleType roleType, Pageable pageable);

    // 이름 + 부모번호 + 출결번호로 유저 찾기
    Optional<UserEntity> findByNicknameAndParentPhoneNumberAndAttendanceNumber(
            String nickname, String parentPhoneNumber, String attendanceNumber);

    // 아이디 + 이름 + 출결번호로 유저 조회
    Optional<UserEntity> findByUsernameAndNicknameAndAttendanceNumber(
            String username, String nickname, String attendanceNumber);

    // 미승인 유저 전체 조회 - 검색어 O + 미승인 + 아이디 존재(NotNull)
    Page<UserEntity> findByIsApprovedFalseAndNicknameContainingAndUsernameIsNotNull(String nickname, Pageable pageable);

    // 미승인 유저 전체 조회 - 검색어 X + 미승인 + 아이디 존재(NotNull)
    Page<UserEntity> findByIsApprovedFalseAndUsernameIsNotNull(Pageable pageable);

    // 전체 학생 조회, 미승인 유저 조회 - 스크롤 Ver
    // [관리자용] 승인된 유저 전체 조회 (List 반환 + Sort 지원)
    List<UserEntity> findByIsApprovedTrueAndRoleType(UserRoleType roleType, Sort sort);

    // [관리자용] 승인된 유저 검색 조회 (List 반환 + Sort 지원)
    List<UserEntity> findByIsApprovedTrueAndNicknameContainingAndRoleType(String nickname, UserRoleType roleType, Sort sort);

    // [관리자용] 미승인이면서 + "Username이 존재하는(Not Null)" 유저만 조회
    List<UserEntity> findByIsApprovedFalseAndUsernameIsNotNull(Sort sort);
}
