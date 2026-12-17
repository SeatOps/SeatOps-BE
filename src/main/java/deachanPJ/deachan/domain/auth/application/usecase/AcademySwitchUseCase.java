package deachanPJ.deachan.domain.auth.application.usecase;

public interface AcademySwitchUseCase {

    AcademySwitchResult switchTo(Long superAdminId, Long academyId);
}
