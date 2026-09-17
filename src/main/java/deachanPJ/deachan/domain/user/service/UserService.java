package deachanPJ.deachan.domain.user.service;

import deachanPJ.deachan.domain.classroom.dto.response.user.AdminUserResponse;
import deachanPJ.deachan.domain.classroom.entity.Reservation;
import deachanPJ.deachan.domain.classroom.repository.ReservationRepository;
import deachanPJ.deachan.domain.jwt.service.JwtService;
import deachanPJ.deachan.domain.user.dto.*;
import deachanPJ.deachan.domain.user.dto.request.*;
import deachanPJ.deachan.domain.user.dto.response.*;
import deachanPJ.deachan.domain.user.entity.UserEntity;
import deachanPJ.deachan.domain.user.entity.enums.SocialProviderType;
import deachanPJ.deachan.domain.user.entity.enums.UserRoleType;
import deachanPJ.deachan.domain.user.repository.UserRepository;
import deachanPJ.deachan.domain.util.JWTUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService extends DefaultOAuth2UserService implements UserDetailsService {

    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final ReservationRepository reservationRepository;

    // 자체 로그인 회원 가입 (존재 여부)
    @Transactional(readOnly = true)
    public Boolean existUser(UserRequestDTO dto) {
        return userRepository.existsByUsername(dto.getUsername());
    }

    // 출결 번호 존재 여부 확인
    @Transactional(readOnly = true)
    public Boolean existAttendanceNumber(UserRequestDTO dto) {
        return userRepository.existsByAttendanceNumber(dto.getAttendanceNumber());
    }

    // 자체 로그인 회원가입 1단계 인증하기 단계 - 기존 학생
    @Transactional(readOnly = true)
    public VerifyExistingUserResponse verifyExistingUser(VerifyExistingUserRequest dto) {

        // 이름, 부모 번호, 출결번호로 유저 조회
        Optional<UserEntity> userOpt = userRepository.findByNicknameAndParentPhoneNumberAndAttendanceNumber(
                dto.nickname(), dto.parentPhoneNumber(), dto.attendanceNumber()
        );

        // 정보가 아에 없는 경우
        if (userOpt.isEmpty()) {
            return VerifyExistingUserResponse.notFound();
        }

        UserEntity user = userOpt.get();

        // 이미 회원가입을 완료 한 경우 (username이 존재하는 경우)
        if (user.getUsername() != null && !user.getUsername().isBlank()) {
            log.info("[Signup] 재원생 인증 실패 (이미 가입됨) - Nickname: {}", dto.nickname());
            return VerifyExistingUserResponse.alreadySignedUp();
        }

        // 인증 성공 (가입하지 않은 기존 재원생임)
        log.info("[Signup] 재원생 인증 성공 - Nickname: {}, ID: {}", dto.nickname(), user.getId());
        return VerifyExistingUserResponse.success(user.getId());
    }

    // 자체 로그인 회원가입 2단계 아이디, 비번 설정 - 기존 학생
    @Transactional
    public CompleteExistingUserResponse completeExistingUserSignup(CompleteExistingUserRequest dto) {
        // 비밀번호 확인
        if (!dto.password().equals(dto.passwordConfirm())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        // 아이디 중복 확인
        if (userRepository.existsByUsername(dto.username())) {
            throw new IllegalArgumentException("이미 존재하는 아이디입니다.");
        }

        // 유저 조회 (PK로 조회)
        UserEntity user = userRepository.findById(dto.userId())
                .orElseThrow(() -> new IllegalArgumentException("유저 정보를 찾을 수 없습니다."));

        // 이미 가입한 유저인지 재확인
        if (user.getUsername() != null) {
            throw new IllegalArgumentException("이미 가입이 완료된 계정입니다.");
        }

        // 계정 정보 업데이트 (아이디, 암호화된 비밀번호)
        user.updateAccountInfo(dto.username(), passwordEncoder.encode(dto.password()));
        //  roleType USER로 재설정
        user.upgradeToUser();

        log.info("[Signup] 기존 재원생 가입 완료 - Username: {}, ID: {}", dto.username(), user.getId());

        return CompleteExistingUserResponse.from(user, "회원가입 요청이 완료되었습니다. 관리자 승인 후 이용 가능합니다.");
    }

    // 자체 로그인 회원 가입 - 신규 학생
    @Transactional
    public UserSignupResponse addUser(UserRequestDTO dto) {

        // 비밀번호와 재입력 비밀번호 일치 여부 확인
        if (!dto.getPassword().equals(dto.getPasswordConfirm())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다. 다시 확인해주세요.");
        }

        if (userRepository.existsByUsername(dto.getUsername())) {
            throw new IllegalArgumentException("이미 유저가 존재합니다.");
        }

        if (userRepository.existsByAttendanceNumber(dto.getAttendanceNumber())) {
            throw new IllegalArgumentException("이미 존재하는 출결번호입니다.");
        }

        UserEntity entity = UserEntity.builder()
                .username(dto.getUsername())
                .password(passwordEncoder.encode(dto.getPassword()))
                .isLock(false)
                .isSocial(false)
                .isApproved(false)
                .roleType(UserRoleType.USER) // 우선 일반 유저로 가입
                .nickname(dto.getNickname())
                .attendanceNumber(dto.getAttendanceNumber())
                .parentPhoneNumber(dto.getParentPhoneNumber())
                .build();

        UserEntity savedUser = userRepository.save(entity);
        log.info("[Signup] 신규 학생 가입 요청 - Username: {}, ID: {}", savedUser.getUsername(), savedUser.getId());
        return UserSignupResponse.from(savedUser, "회원가입 요청이 완료되었습니다. 관리자 승인 후 이용 가능합니다.");
    }

    // 소셜로그인 추가 정보 기입 단계
    @Transactional
    public SocialSignupResponse completeSocialSignup(SocialSignupInfoRequest dto) {
        // (유저 조회 및 검증)
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        UserEntity entity = userRepository.findByUsernameAndIsSocial(username, true)
                .orElseThrow(() -> new UsernameNotFoundException("해당 소셜 유저를 찾을 수 없습니다."));

        if (entity.getRoleType() == UserRoleType.USER) {
            throw new IllegalArgumentException("이미 가입 완료된 회원입니다.");
        }

        if (userRepository.existsByAttendanceNumber(dto.attendanceNumber())) {
            throw new IllegalArgumentException("이미 존재하는 출결번호입니다.");
        }

        // 데이터 업데이트 및 권한 승격
        entity.completeInfo(dto.nickname(), dto.attendanceNumber(), dto.parentPhoneNumber());
        entity.upgradeToUser(); // 이제 DB상에서 권한은 USER가 됨
        userRepository.save(entity);

        // 새로운 USER 권한의 토큰 발급
        // 기존에 DB에 저장되어 있던 GUEST용 리프레시 토큰들 삭제 (보안 및 데이터 정리)
        jwtService.removeRefreshUser(username);

        // 새로운 토큰 생성 (role에 "ROLE_USER" 주입)
        String newAccessToken = JWTUtil.createJWT(username, "ROLE_USER", true);
        String newRefreshToken = JWTUtil.createJWT(username, "ROLE_USER", false);

        // 새 리프레시 토큰 DB 저장
        jwtService.addRefresh(username, newRefreshToken);

        log.info("[Signup] 소셜 회원가입 완료 - Username: {}, Nickname: {}", username, dto.nickname());

        // 4. 새 토큰들을 포함하여 응답 반환
        return SocialSignupResponse.from(
                entity,
                "소셜 회원가입 요청이 완료되었습니다.",
                newAccessToken,
                newRefreshToken
        );
    }

    // 자체 로그인
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {

        // 유저 조회 (없으면 예외 발생 -> 나중에 BadCredentialsException으로 처리됨)
        UserEntity entity = userRepository.findByUsernameAndIsLockAndIsSocial(username, false, false)
                .orElseThrow(() -> {
                    // [로그] 로그인 실패 (계정 없음) -> 보안상 아이디/비번 틀림으로 처리되지만 로그는 남김
                    log.warn("[Login] 로그인 실패 (계정 없음) - Username: {}", username);
                    return new UsernameNotFoundException(username);
                });

        // 직접 예외를 던지는 대신, 빌더에서 'disabled' 속성을 설정합니다.
        // isApproved가 true(1)이면 -> disabled(false) -> 활성화됨
        // isApproved가 false(0)이면 -> disabled(true) -> 비활성화됨 (로그인 차단)
        return User.builder()
                .username(entity.getUsername())
                .password(entity.getPassword())
                .roles(entity.getRoleType().name())
                .accountLocked(entity.getIsLock())
                .disabled(!entity.getIsApproved()) // 미승인 시 계정 비활성화 처리
                .build();
    }

    // 자체 로그인 회원 정보 수정 (닉네임, 출결번호, 부모번호)
    @Transactional
    public Long updateUser(UserRequestDTO dto) throws AccessDeniedException {

        // 본인만 수정 가능 검증
        String sessionUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        if (!sessionUsername.equals(dto.getUsername())) {
            throw new AccessDeniedException("본인 계정만 수정 가능");
        }

        // 조회
        UserEntity entity = userRepository.findByUsernameAndIsLockAndIsSocial(dto.getUsername(), false, false)
                .orElseThrow(() -> new UsernameNotFoundException(dto.getUsername()));

        // 출결번호 중복 체크 (자신의 번호가 아닌데 이미 다른 유저가 쓰고 있는 경우)
        if (!entity.getAttendanceNumber().equals(dto.getAttendanceNumber()) &&
                userRepository.existsByAttendanceNumber(dto.getAttendanceNumber())) {
            throw new IllegalArgumentException("이미 존재하는 출결번호입니다.");
        }

        // 수정
        entity.updateUser(dto);

        log.info("[User] 정보 수정 완료 - Username: {}", dto.getUsername());

        return userRepository.save(entity).getId();
    }

    // 비밀번호 체크 로직
    @Transactional(readOnly = true)
    public Boolean checkCurrentPassword(String rawPassword) {

        // 로그인한 유저 정보 조회 가져오기
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        UserEntity entity = userRepository.findByUsernameAndIsLockAndIsSocial(username, false, false)
                .orElseThrow(() -> new UsernameNotFoundException("유저를 찾을 수 없습니다."));

        return passwordEncoder.matches(rawPassword, entity.getPassword());
    }

    // 비밀번호 변경 로직
    @Transactional
    public void updatePassword(UserRequestDTO dto) throws AccessDeniedException {

        // 본인 여부 확인
        String sessionUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        if (!sessionUsername.equals(dto.getUsername())) {
            throw new AccessDeniedException("본인 계정만 수정 가능");
        }

        // 비밀번호 재입력 일치 여부 확인 (DB 조회보다 가벼운 로직을 먼저 처리)
        if (!dto.getPassword().equals(dto.getPasswordConfirm())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다. 다시 입력해주세요.");
        }

        // 유저 조회 (entity 변수 선언)
        UserEntity entity = userRepository.findByUsernameAndIsLockAndIsSocial(dto.getUsername(), false, false)
                .orElseThrow(() -> new UsernameNotFoundException(dto.getUsername()));

        // 기존 비밀번호와 동일한지 확인 (이제 entity를 사용할 수 있음)
        if (passwordEncoder.matches(dto.getPassword(), entity.getPassword())) {
            throw new IllegalArgumentException("이미 사용 중인 비밀번호입니다.");
        }

        // 비밀번호 암호화 후 저장
        entity.updatePassword(passwordEncoder.encode(dto.getPassword()));
        userRepository.save(entity);
        log.info("[User] 비밀번호 변경 완료 - Username: {}", dto.getUsername());
    }

    /**
     * [공통 내부 메서드] 유저 엔티티를 받아서 검증 후 삭제하는 로직
     */
    private void performUserDeletion(UserEntity user) {
        // 1. [검사] 아직 끝나지 않은(미래/진행중) 강의 예약이 있는지 확인
        List<Reservation> activeReservations = reservationRepository.findAllByUserAndLecture_EndTimeAfter(
                user, LocalDateTime.now()
        );

        if (!activeReservations.isEmpty()) {
            throw new IllegalArgumentException("현재 수강 중이거나 예정된 강의가 있습니다. 해당 예약을 먼저 취소해주세요.");
        }

        // 2. 토큰 삭제 (String username 필요)
        jwtService.removeRefreshUser(user.getUsername());

        // 3. 과거 예약 내역 삭제 (자식 데이터)
        reservationRepository.deleteByUser(user);

        // 4. 유저 삭제 (부모 데이터)
        userRepository.delete(user);

        log.info("[User] 회원 삭제 완료 - ID: {}, Username: {}", user.getId(), user.getUsername());
    }

    /**
     * [관리자용] 회원 강제 탈퇴 (ID 기반)
     */
    @Transactional
    public void kickUser(String adminUsername, Long userId) {

        // 관리자 검증
        checkAdmin(adminUsername);

        // 삭제할 유저 조회
        UserEntity targetUser = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 유저입니다. ID: " + userId));

        log.info("[Admin] 강제 탈퇴 로직 실행 - Admin: {}, Target: {}", adminUsername, targetUser.getUsername());

        // 공통 로직 호출
        performUserDeletion(targetUser);
    }

    /**
     * [본인용] 회원 탈퇴 (Username 기반)
     * - UserController에서 호출
     */
    @Transactional
    public void withdrawUser(String username) {
        UserEntity user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 유저입니다: " + username));

        // 공통 로직 호출
        performUserDeletion(user);
    }

    // 소셜 로그인 (매 로그인시 : 신규 = 가입, 기존 = 업데이트)
    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {

        // 소셜 서비스(구글/네이버)에서 유저 정보를 가져옵니다.
        OAuth2User oAuth2User = super.loadUser(userRequest);

        // 데이터
        Map<String, Object> attributes;
        List<GrantedAuthority> authorities;

        String username;
        String role = UserRoleType.GUEST.name(); // 12/30 : USER -> GUEST로 수정
        String nickname;

        // provide(naver or google) 제공자별 데이터 획득
        String registrationId = userRequest.getClientRegistration().getRegistrationId().toUpperCase(); // 네이버인지, 구글인지

        if (registrationId.equals(SocialProviderType.NAVER.name())) {

            attributes = (Map<String, Object>) oAuth2User.getAttributes().get("response");
            username = registrationId + "_" + attributes.get("id");
            nickname = attributes.get("name").toString(); // 네이버에 name 사용

        } else if (registrationId.equals(SocialProviderType.GOOGLE.name())) {

            attributes = (Map<String, Object>) oAuth2User.getAttributes();
            username = registrationId + "_" + attributes.get("sub");
            nickname = attributes.get("name").toString();

        } else {
            throw new OAuth2AuthenticationException("지원하지 않는 소셜 로그인입니다.");
        }

        // 데이터베이스 조회 -> 존재하면 업데이트, 없으면 신규 가입
        Optional<UserEntity> entity = userRepository.findByUsernameAndIsSocial(username, true);
        if (entity.isPresent()) {

            // 이미 가입된 소셜 로그인유저인데 아직 승인되지 않았다면 에외
            if (!entity.get().getIsApproved()) {
                log.warn("[OAuth2] 로그인 차단 (미승인) - Username: {}", username);
                throw new OAuth2AuthenticationException("관리자 승인 대기 중인 계정입니다.");
            }

            // role 조회
            // 기존 유저는 DB에 저장된 실제 권한을 가져옴 (USER, ADMIN 등)
            role = entity.get().getRoleType().name();

            // 기존 유저 업데이트
            UserRequestDTO dto = new UserRequestDTO();
            dto.setNickname(nickname);
            entity.get().updateUser(dto);

            userRepository.save(entity.get());
        } else {
            // 신규 유저 추가 시 roleType을 GUEST로 명시
            UserEntity newUserEntity = UserEntity.builder()
                    .username(username)
                    .password("")
                    .isLock(false)
                    .isSocial(true)
                    .isApproved(false)
                    .socialProviderType(SocialProviderType.valueOf(registrationId))
                    .roleType(UserRoleType.GUEST) // USER -> GUEST로 수정
                    .nickname(nickname)
                    .build();

            userRepository.save(newUserEntity);
            log.info("[OAuth2] 신규 소셜 계정 생성 (미승인) - Username: {}, Provider: {}", username, registrationId);
        }

        authorities = List.of(new SimpleGrantedAuthority(role));

        return new CustomOAuth2User(attributes, authorities, username);
    }

    // 자체/소셜 유저 정보 조회
    @Transactional(readOnly = true)
    public UserResponseDTO readUser(){

        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        //만약 로그인하지 않은 유저가 조회를 했을 경우, 시큐리티 인가설정에서 막긴할텐데, 어나니머스유저라는 String 갑싱 불
        if ("anonymousUser".equals(username)) {
            throw new AccessDeniedException("로그인이 필요한 서비스입니다.");
        }

        UserEntity entity = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new UsernameNotFoundException("해당 유저를 찾을 수 없습니다: " + username));

        return new UserResponseDTO(
                username,
                entity.getIsSocial(),
                entity.getNickname(),
                entity.getAttendanceNumber(),
                entity.getParentPhoneNumber(),
                entity.getRoleType().name());
    }

    // 아이디 찾기
    @Transactional(readOnly = true)
    public FindUsernameResponse findUsername(FindUsernameRequest dto) {

        // [수정] 출결번호 포맷팅 (예: 206 -> 0206)
        String fixedAttendanceNumber = resolveAttendanceNumber(dto.attendanceNumber());

        // 정보가 모두 일치하는 유저 조회
        UserEntity user = userRepository.findByNicknameAndParentPhoneNumberAndAttendanceNumber(
                dto.nickname().trim(),
                dto.parentPhoneNumber().trim(),
                fixedAttendanceNumber
        ).orElseThrow(() -> new IllegalArgumentException("입력하신 정보와 일치하는 계정이 없습니다."));

        //  응답 DTO로 변환하여 반환
        return FindUsernameResponse.from(user, "일치하는 계정을 찾았습니다.");
    }

    // 마이페이지 - 비밀번호 재설정 (총 2단계)
    // 1단계: 비밀번호 재설정을 위한 본인 인증 확인
    @Transactional(readOnly = true)
    public void verifyUserForPasswordReset(PasswordVerifyRequest dto) {
        String fixedAttendanceNumber = resolveAttendanceNumber(dto.attendanceNumber());

        userRepository.findByUsernameAndNicknameAndAttendanceNumber(
                dto.username().trim(),
                dto.nickname().trim(),
                fixedAttendanceNumber // <--- 보정된 출결번호 사용!
        ).orElseThrow(() -> new IllegalArgumentException("입력하신 정보와 일치하는 유저를 찾을 수 없습니다."));
    }

    // 2단계: 실제 비밀번호 재설정
    @Transactional
    public PasswordResetResponse resetPassword(PasswordResetRequest dto) {

        // 새 비밀번호 일치 확인
        if (!dto.newPassword().equals(dto.passwordConfirm())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        String fixedAttendanceNumber = resolveAttendanceNumber(dto.attendanceNumber());

        // 유저 정보 재검증 및 조회
        UserEntity user = userRepository.findByUsernameAndNicknameAndAttendanceNumber(
                dto.username().trim(),
                dto.nickname().trim(),
                fixedAttendanceNumber // <--- 보정된 출결번호 사용!
        ).orElseThrow(() -> new IllegalArgumentException("유저 정보를 다시 확인해주세요."));

        // 기존 비밀번호와 동일한지 확인
        if (passwordEncoder.matches(dto.newPassword(), user.getPassword())) {
            throw new IllegalArgumentException("이미 사용 중인 비밀번호입니다.");
        }

        // 비밀번호 암호화 및 변경
        user.updatePassword(passwordEncoder.encode(dto.newPassword()));

        log.info("[User] 비밀번호 재설정 완료 - Username: {}", dto.username());

        return PasswordResetResponse.from(user, "비밀번호 재설정이 완료되었습니다. 다시 로그인해주세요.");
    }

    //전체 유저 조회 - AdminController

    /**
     * [관리자] 승인된 전체 학생 조회 (스크롤용 전체 List)
     * - 정렬 기준: sortBy (출결번호, 이름, 가입일)
     * - 정렬 방향: direction (asc 오름차순, desc 내림차순)
     * - 검색: keyword (이름)
     */
    @Transactional(readOnly = true)
    public List<AdminUserResponse> getApprovedUsers(String sortBy, String direction, String keyword, String adminUsername) {

        checkAdmin(adminUsername);

        // 정렬 조건 생성
        Sort sort = createSort(sortBy, direction);

        List<UserEntity> users;

        // 검색어 유무에 따른 조회 (Repository 메서드 호출)
        if (keyword != null && !keyword.isBlank()) {
            users = userRepository.findByIsApprovedTrueAndNicknameContainingAndRoleType(
                    keyword, UserRoleType.USER, sort
            );
        } else {
            users = userRepository.findByIsApprovedTrueAndRoleType(UserRoleType.USER, sort);
        }

        // Entity -> DTO 변환 (넘버링 적용)
        return mapToAdminResponseWithRowNum(users);
    }

    /**
     * [관리자] 미승인(가입 대기) 학생 조회
     */
    @Transactional(readOnly = true)
    public List<AdminUserResponse> getUnapprovedUsers(String sortBy, String direction, String adminUsername) {

        checkAdmin(adminUsername);

        // 정렬 조건 생성
        Sort sort = createSort(sortBy, direction);

        // 미승인 유저 조회
        List<UserEntity> users = userRepository.findByIsApprovedFalseAndUsernameIsNotNull(sort);

        // Entity -> DTO 변환 (넘버링 적용)
        return mapToAdminResponseWithRowNum(users);
    }

    // 미승인 유저 승인 처리
    @Transactional
    public void approveUser(String username, Long userId) {

        checkAdmin(username);

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 유저를 찾을 수 없습니다."));
        user.approve(); // isApproved를 true로 변경
        log.info("[Admin] 유저 가입 승인 - Admin: {}, UserID: {}, Username: {}", username, userId, user.getUsername());
    }

    // 미승인 유저 거절 처리
    @Transactional
    public void rejectUser(String username, Long userId) {

        checkAdmin(username);

        // 삭제할 유저 존재 확인
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("해당 유저를 찾을 수 없습니다."));

        String deletedUsername = user.getUsername(); // 로그용

        // 삭제된 유저의 리프레시 토큰이 있다면 함께 제거
        if (deletedUsername != null) {
            jwtService.removeRefreshUser(deletedUsername);
        }

        // 유저 삭제 (거절 처리)
        userRepository.delete(user);
        log.info("[Admin] 유저 가입 거절(삭제) - Admin: {}, DeletedUser: {}", username, deletedUsername);
    }

    // ================= Private Helper Methods 내부 가공 메서드 =================

    // [검증 로직] DB에서 조회하여 진짜 관리자인지 확인
    private void checkAdmin(String username) {
        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }
    }


    // 출결번호 앞자이 0일경우 0 누락시 0 붙여주는 코드
    private String resolveAttendanceNumber(String rawNumber) {
        if (rawNumber == null) return null;

        String trimmed = rawNumber.trim();

        // 숫자로만 되어 있고, 4자리보다 짧으면 앞에 0을 채움 (예: "206" -> "0206")
        if (trimmed.matches("\\d+") && trimmed.length() < 4) {
            return String.format("%04d", Integer.parseInt(trimmed));
        }

        return trimmed;
    }

    // [핵심] 리스트에 1, 2, 3... 순번(rowNum)을 매겨서 DTO로 변환
    private List<AdminUserResponse> mapToAdminResponseWithRowNum(List<UserEntity> users) {
        List<AdminUserResponse> responseList = new ArrayList<>();
        long rowNum = 1; // 1번부터 시작

        for (UserEntity user : users) {
            // record의 from 메서드 활용
            responseList.add(AdminUserResponse.from(user, rowNum++));
        }
        return responseList;
    }

    // 정렬(Sort) 객체 생성 로직
    private Sort createSort(String sortBy, String direction) {
        // 정렬 방향 (기본값: DESC 내림차순)
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;

        String property;
        switch (sortBy) {
            case "attendance":
                property = "attendanceNumber"; // 출결번호 기준
                break;
            case "name":
                property = "nickname"; // 학생 이름 기준
                break;
            case "date":
            default:
                property = "createdDate"; // 가입일시 기준 (기본값)
                break;
        }

        return Sort.by(dir, property);
    }

}
