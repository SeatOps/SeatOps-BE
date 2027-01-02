package deachanPJ.deachan.domain.user.domain.repository;

import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.global.security.NotTenantScoped;

import java.util.List;
import java.util.Optional;

public interface UserRepository {

    @NotTenantScoped(reason = "로그인 전이라 학원을 모른다. 아이디는 서비스 전체에서 유일하다")
    Optional<User> findByUsername(String username);

    @NotTenantScoped(reason = "토큰 재발급. 서명을 확인한 토큰의 본인 ID로만 찾고, 학원은 이 결과에서 얻는다")
    Optional<User> findById(Long userId);

    @NotTenantScoped(reason = "슈퍼어드민은 학원에 속하지 않는다")
    boolean existsSuperAdmin();

    User save(User user);

    @NotTenantScoped(reason = "아이디는 서비스 전체에서 유일하다")
    boolean existsByUsername(String username);

    boolean existsByEmail(Long academyId, String email);

    @NotTenantScoped(reason = "아이디 찾기. 로그인 전이라 학원을 알 수 없고 여러 학원에 가입했을 수 있음")
    List<User> findAllByEmail(String email);

    /** @return 바뀐 계정이 없으면 false */
    boolean updatePassword(Long academyId, Long userId, String passwordHash);
}
