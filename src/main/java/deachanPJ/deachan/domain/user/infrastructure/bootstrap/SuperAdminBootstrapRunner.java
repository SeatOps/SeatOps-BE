package deachanPJ.deachan.domain.user.infrastructure.bootstrap;

import deachanPJ.deachan.domain.user.application.usecase.CreateFirstSuperAdminCommand;
import deachanPJ.deachan.domain.user.application.usecase.SuperAdminBootstrapUseCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 서버가 뜰 때 환경변수 SUPER_ADMIN_* 로 첫 슈퍼어드민을 한 번만 만든다. */
@Component
public class SuperAdminBootstrapRunner implements ApplicationRunner {

    private final SuperAdminBootstrapUseCase bootstrapUseCase;
    private final CreateFirstSuperAdminCommand command;

    public SuperAdminBootstrapRunner(
            SuperAdminBootstrapUseCase bootstrapUseCase,
            @Value("${app.super-admin.login-id}") String username,
            @Value("${app.super-admin.password}") String password,
            @Value("${app.super-admin.name}") String name,
            @Value("${app.super-admin.email}") String email) {
        this.bootstrapUseCase = bootstrapUseCase;
        this.command = new CreateFirstSuperAdminCommand(username, password, name, email);
    }

    @Override
    public void run(ApplicationArguments args) {
        bootstrapUseCase.createFirstSuperAdmin(command);
    }
}
