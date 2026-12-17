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
     * 전환하지 않은 슈퍼어드민은 학원 관리자 API를 쓸 수 없으므로 academyId 없이 학원 데이터에 닿지 않는다.
     */
    List<Role> effectiveRoles() {
        return isSwitched() ? List.of(role, Role.ACADEMY_ADMIN) : List.of(role);
    }
}
