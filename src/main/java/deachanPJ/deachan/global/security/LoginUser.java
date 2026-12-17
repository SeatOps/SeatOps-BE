package deachanPJ.deachan.global.security;

import java.util.List;

/**
 * 로그인한 사용자. 컨트롤러에서 {@code @CurrentUser LoginUser user}로 받아 서비스에는 필요한 값만 넘긴다.
 *
 * @param academyId 학원 관리자·학생은 자기 학원, 슈퍼어드민은 학원 전환 중일 때만 값이 있다
 */
public record LoginUser(Long userId, Role role, Long academyId) {

    /** 슈퍼어드민이 학원을 골라 그 학원 관리자 일을 대신하는 상태인가 */
    public boolean isSwitched() {
        return role == Role.SUPER_ADMIN && academyId != null;
    }

    /**
     * hasRole(...)로 검사할 역할들. 학원 전환 상태면 학원 관리자 역할도 함께 가진다.
     * academyId 없는 슈퍼어드민에게는 절대 주지 않는다. 주면 학원을 정하지 않은 채 관리자 API를 쓰게 된다.
     */
    List<Role> effectiveRoles() {
        if (role == Role.SUPER_ADMIN && academyId != null) {
            return List.of(Role.SUPER_ADMIN, Role.ACADEMY_ADMIN);
        }
        return List.of(role);
    }
}
