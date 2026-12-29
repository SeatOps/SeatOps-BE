package deachanPJ.deachan.global.security;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** users·academy 엔티티는 각 도메인이 만들기 때문에, 여기서는 상태 두 칸만 읽는 쿼리를 쓴다. */
@Repository
@RequiredArgsConstructor
public class AccountStatusRepositoryAdapter implements AccountStatusRepository {

    private static final String SUSPENDED = "SUSPENDED";

    private final EntityManager entityManager;

    @Override
    public Optional<AccountStatus> findStatus(Long userId, Long academyId) {
        @SuppressWarnings("unchecked")
        List<Tuple> rows = entityManager.createNativeQuery("""
                        SELECT u.status AS user_status, a.status AS academy_status
                        FROM users u LEFT JOIN academy a ON a.academy_id = :academyId
                        WHERE u.user_id = :userId
                        """, Tuple.class)
                .setParameter("userId", userId)
                .setParameter("academyId", academyId)
                .getResultList();
        return rows.stream().findFirst()
                .map(row -> new AccountStatus(
                        SUSPENDED.equals(row.get("user_status")),
                        SUSPENDED.equals(row.get("academy_status"))));
    }
}
