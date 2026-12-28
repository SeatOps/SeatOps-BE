package deachanPJ.deachan.domain.user.application.service;

import deachanPJ.deachan.domain.user.application.usecase.CreateFirstSuperAdminCommand;
import deachanPJ.deachan.domain.user.application.usecase.SuperAdminBootstrapUseCase;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SuperAdminBootstrapService implements SuperAdminBootstrapUseCase {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void createFirstSuperAdmin(CreateFirstSuperAdminCommand command) {
        if (command.isEmpty() || userRepository.existsSuperAdmin()) {
            return;
        }
        if (!command.isComplete()) {
            log.warn("event=super_admin_bootstrap_skipped reason=INCOMPLETE_SETTINGS");
            return;
        }
        try {
            User created = userRepository.save(User.createSuperAdmin(
                    command.username(), passwordEncoder.encode(command.password()), command.name(), command.email()));
            log.info("event=super_admin_bootstrap_created createdUserId={}", created.getId());
        } catch (DataIntegrityViolationException e) {
            // 서버 두 대가 동시에 떴거나 같은 아이디를 쓰는 계정이 이미 있다. 서버는 그대로 뜨게 한다
            log.warn("event=super_admin_bootstrap_skipped reason=LOGIN_ID_TAKEN");
        }
    }
}
