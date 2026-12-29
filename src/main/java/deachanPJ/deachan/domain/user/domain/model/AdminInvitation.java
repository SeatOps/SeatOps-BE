package deachanPJ.deachan.domain.user.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Duration;
import java.time.LocalDateTime;

/** 관리자 초대. 이메일·토큰 해시 로그 노출 방지를 위해 toString 미생성 */
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class AdminInvitation {

    public static final Duration VALID_FOR = Duration.ofHours(24);

    private final Long id;
    private final Long academyId;
    private final String name;
    private final String username;
    private final String email;
    private final byte[] tokenHash;
    private final LocalDateTime expiresAt;
    private final LocalDateTime usedAt;

    public static AdminInvitation issue(
            Long academyId, String name, String username, String email, byte[] tokenHash,
            LocalDateTime now
    ) {
        return new AdminInvitation(null, academyId, name, username, email, tokenHash,
                now.plus(VALID_FOR), null);
    }

    public static AdminInvitation reconstruct(
            Long id, Long academyId, String name, String username, String email,
            byte[] tokenHash, LocalDateTime expiresAt, LocalDateTime usedAt) {
        return new AdminInvitation(id, academyId, name, username, email, tokenHash, expiresAt, usedAt);
    }

    public boolean isSamePerson(Long academyId, String email) {
        return this.academyId.equals(academyId) && this.email.equalsIgnoreCase(email);
    }
}
