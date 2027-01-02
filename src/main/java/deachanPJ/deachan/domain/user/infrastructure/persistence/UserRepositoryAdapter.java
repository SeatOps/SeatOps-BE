package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.global.security.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class UserRepositoryAdapter implements UserRepository {

    private final SpringDataUserRepository springDataUserRepository;
    private final UserPersistenceMapper userPersistenceMapper;
    private final Clock clock;

    @Override
    public Optional<User> findByUsername(String username) {
        return springDataUserRepository.findByUsername(username).map(userPersistenceMapper::toDomain);
    }

    @Override
    public Optional<User> findById(Long userId) {
        return springDataUserRepository.findById(userId).map(userPersistenceMapper::toDomain);
    }

    @Override
    public boolean existsSuperAdmin() {
        return springDataUserRepository.existsByRole(Role.SUPER_ADMIN);
    }

    @Override
    public boolean existsByUsername(String username) {
        return springDataUserRepository.existsByUsername(username);
    }

    @Override
    public boolean existsByEmail(Long academyId, String email) {
        return springDataUserRepository.existsByAcademyIdAndEmail(academyId, email);
    }

    @Override
    public List<User> findAllByEmail(String email) {
        return springDataUserRepository.findAllByEmail(email).stream().map(userPersistenceMapper::toDomain).toList();
    }

    @Override
    @Transactional
    public boolean updatePassword(Long academyId, Long userId, String passwordHash) {
        return springDataUserRepository.updatePassword(academyId, userId, passwordHash, LocalDateTime.now(clock)) == 1;
    }

    /** 지금은 새 계정 저장만 쓴다. 수정은 회원 관리 작업에서 더한다. */
    @Override
    public User save(User user) {
        if (user.getId() != null) {
            throw new UnsupportedOperationException("기존 계정 수정은 아직 지원하지 않습니다");
        }
        return userPersistenceMapper.toDomain(springDataUserRepository.save(userPersistenceMapper.toEntity(user)));
    }
}
