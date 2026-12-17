package deachanPJ.deachan.global.security;

import java.util.Optional;

/** 쓰기 요청 직전에 사용자·학원이 정지됐는지 확인하는 조회 전용 포트. */
public interface AccountStatusRepository {

    /**
     * @param academyId 토큰의 학원. 전환하지 않은 슈퍼어드민이면 null
     * @return 사용자가 없으면(탈퇴) 빈 값
     */
    Optional<AccountStatus> findStatus(Long userId, Long academyId);

    record AccountStatus(boolean userSuspended, boolean academySuspended) {
    }
}
