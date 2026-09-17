package deachanPJ.deachan.domain.user.controller;

import deachanPJ.deachan.domain.classroom.dto.request.PasswordCheckRequest;
import deachanPJ.deachan.domain.user.dto.request.*;
import deachanPJ.deachan.domain.user.dto.response.*;
import deachanPJ.deachan.domain.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class UserController {

    private final UserService userService;

    // 자체 로그인 유저 존재 확인
    @PostMapping(value = "/user/exist/username", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Boolean> existUserApi(
            @Validated(UserRequestDTO.usernameExistGroup.class) @RequestBody UserRequestDTO dto
    ) {
        log.info("[User] 아이디 중복 확인 요청 - Username: {}", dto.getUsername());
        return ResponseEntity.ok(userService.existUser(dto));
    }

    // 2. 출결번호 중복 확인 (새로 추가)
    @PostMapping(value = "/user/exist/attendance", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Boolean> existAttendanceApi(
            @Validated(UserRequestDTO.attendanceExistGroup.class) @RequestBody UserRequestDTO dto
    ) {
        log.info("[User] 출결번호 중복 확인 요청 - AttendanceNum: {}", dto.getAttendanceNumber());
        return ResponseEntity.ok(userService.existAttendanceNumber(dto));
    }

    // 자체 로그인 회원가입 1단계 재원생 인증하기 - 기존 학생
    @PostMapping("/user/verify-existing")
    public ResponseEntity<VerifyExistingUserResponse> verifyExistingUser(
            @RequestBody VerifyExistingUserRequest dto
    ) {
        log.info("[User] 재원생 인증 시도 - Nickname: {}, PhoneLast4: {}", dto.nickname(), dto.parentPhoneNumber());
        VerifyExistingUserResponse response = userService.verifyExistingUser(dto);
        return ResponseEntity.ok(response);
    }

    // 자체 로그인 회원가입 2단계 아이디, 비번 설정 - 기존 학생
    @PostMapping("/user/complete-existing")
    public ResponseEntity<CompleteExistingUserResponse> completeExistingUser(
            @Valid @RequestBody CompleteExistingUserRequest dto
    ) {
        log.info("[User] 재원생 가입 요청 - Username: {}, UserId: {}", dto.username(), dto.userId());
        CompleteExistingUserResponse response = userService.completeExistingUserSignup(dto);
        return ResponseEntity.ok(response);
    }

    // 자체 로그인 회원가입 - 신규 학생
    @PostMapping(value = "/user/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserSignupResponse> joinApi(
            @Validated(UserRequestDTO.addGroup.class) @RequestBody UserRequestDTO dto) {

        log.info("[User] 신규 회원가입 요청 - Username: {}, Nickname: {}", dto.getUsername(), dto.getNickname());

        // 서비스 호출
        UserSignupResponse response = userService.addUser(dto);

        // 201 Created 상태코드와 함께 응답
        return ResponseEntity.status(201).body(response);
    }

    // 소셜 로그인 추가 정보 기입(소셜 로그인 회원가입)
    @PostMapping(value = "/user/socialSignup", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SocialSignupResponse> completeSocialSignup(
            @Valid @RequestBody SocialSignupInfoRequest dto) {
        // 현재 인증된 소셜 유저 이름 가져오기
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        // [로그] 소셜 회원가입 완료 요청
        log.info("[User] 소셜 회원가입 추가정보 기입 - User: {}, Nickname: {}", username, dto.nickname());

        SocialSignupResponse response = userService.completeSocialSignup(dto);

        return ResponseEntity.ok(response);
    }

    // 유저 정보 조회 (GUEST유저 정보 조회용으로도 사용)
    // 아이디, 소셜로그인여부, 닉네임반환
    @GetMapping("/user/mypage") // consumes 삭제!
    public ResponseEntity<UserResponseDTO> userMeApi() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[User] 마이페이지 정보 조회 - User: {}", username);

        UserResponseDTO response = userService.readUser();

        return ResponseEntity.ok(response);
    }

    // 비밀번호 체크 로직
    @PostMapping("/user/verify-password")
    public ResponseEntity<String> verifyPasswordApi(@RequestBody PasswordCheckRequest dto) {

        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        log.info("[User] 비밀번호 확인 시도 - User: {}", username);

        boolean isMatch = userService.checkCurrentPassword(dto.getPassword());

        if (isMatch) {
            return ResponseEntity.ok("인증에 성공하였습니다.");
        } else {
            // 비밀번호가 틀리면 400 에러를 던져 프론트에서 처리하게 함
            log.warn("[User] 비밀번호 확인 실패 (불일치) - User: {}", username);
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }
    }

    // 유저 정보 수정
    @PutMapping(value = "/user/mypage", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> updateUserApi(
            @Validated(UserRequestDTO.updateGroup.class) @RequestBody UserRequestDTO dto
    ) throws AccessDeniedException {

        String sessionUser = SecurityContextHolder.getContext().getAuthentication().getName();

        // [로그] 정보 수정 요청
        log.info("[User] 정보 수정 요청 - User: {}, Target: {}", sessionUser, dto.getUsername());

        // 서비스에서 수정된 유저의 ID를 받아옴
        Long userId = userService.updateUser(dto);

        // 응답 데이터 구성
        Map<String, Object> responseBody = new HashMap<>();
        responseBody.put("userId", userId);
        responseBody.put("message", "정보 수정이 완료되었습니다.");

        return ResponseEntity.ok(responseBody);
    }

    // 마이페이지 - 비밀번호 변경
    @PatchMapping(value = "/user/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> updatePasswordApi(
            @Validated(UserRequestDTO.passwordGroup.class) @RequestBody UserRequestDTO dto
    ) throws AccessDeniedException {

        String sessionUser = SecurityContextHolder.getContext().getAuthentication().getName();

        // [로그] 비밀번호 변경 시도 (성공 여부는 서비스 로직에서 예외가 안 나면 성공)
        log.info("[User] 비밀번호 변경 요청 - User: {}", sessionUser);

        userService.updatePassword(dto);

        return ResponseEntity.ok("비밀번호가 성공적으로 변경되었습니다.");
    }

    // 아이디 찾기
    @PostMapping("/user/find-username")
    public ResponseEntity<FindUsernameResponse> findUsername(@RequestBody FindUsernameRequest dto) {

        log.info("[User] 아이디 찾기 요청 - Nickname: {}, PhoneLast4: {}", dto.nickname(), dto.parentPhoneNumber());
        FindUsernameResponse response = userService.findUsername(dto);
        return ResponseEntity.ok(response);
    }

    // 비밀번호 찾기 - 1단계: 본인 인증
    @PostMapping("/user/verify-reset-password")
    public ResponseEntity<String> verifyResetPassword(@RequestBody PasswordVerifyRequest dto) {

        log.info("[User] 비밀번호 재설정 인증 시도 - Username: {}, Nickname: {}", dto.username(), dto.nickname());
        userService.verifyUserForPasswordReset(dto);
        return ResponseEntity.ok("인증 완료");
    }

    // 비밀번호 찾기 - 2단계: 비밀번호 재설정
    @PostMapping("/user/reset-password")
    public ResponseEntity<PasswordResetResponse> resetPassword(@RequestBody PasswordResetRequest dto) {

        log.info("[User] 비밀번호 재설정(초기화) 수행 - Username: {}", dto.username());
        PasswordResetResponse response = userService.resetPassword(dto);
        return ResponseEntity.ok(response);
    }

    // 본인 회원 탈퇴
    @DeleteMapping("/user/mypage")
    public ResponseEntity<String> withdraw() {
        // 1. 토큰에서 내 아이디 추출
        String myUsername = SecurityContextHolder.getContext().getAuthentication().getName();

        log.warn("[User] 회원 탈퇴 요청 (자진 탈퇴) - User: {}", myUsername);

        // 2. 서비스 호출
        userService.withdrawUser(myUsername);

        return ResponseEntity.ok("회원 탈퇴가 완료되었습니다.");
    }
}
