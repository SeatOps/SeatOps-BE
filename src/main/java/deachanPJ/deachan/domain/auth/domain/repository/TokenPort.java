package deachanPJ.deachan.domain.auth.domain.repository;

import deachanPJ.deachan.domain.auth.domain.model.RefreshSession;
import deachanPJ.deachan.global.security.NotTenantScoped;
import deachanPJ.deachan.global.security.Role;

import java.util.Optional;

/** 토큰 발급과 검증. */
@NotTenantScoped(reason = "학원 데이터를 조회하지 않고 토큰만 만들고 읽는다")
public interface TokenPort {

    /** @param academyId 슈퍼어드민이면 null */
    String issueAccessToken(Long userId, Role role, Long academyId);

    /** 슈퍼어드민이 한 학원의 관리자 API를 대신 쓰는 짧은 토큰 */
    String issueSwitchToken(Long superAdminId, Long academyId);

    String issueRefreshToken(RefreshSession session);

    /** @return 서명·만료·종류가 맞지 않으면 빈 값 */
    Optional<RefreshSession> parseRefreshToken(String refreshToken);
}
