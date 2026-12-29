package deachanPJ.deachan.domain.user.application.usecase;

public interface SuperAdminBootstrapUseCase {

    /** 슈퍼어드민이 한 명도 없고 값이 모두 있을 때만 만든다. */
    void createFirstSuperAdmin(CreateFirstSuperAdminCommand command);
}
