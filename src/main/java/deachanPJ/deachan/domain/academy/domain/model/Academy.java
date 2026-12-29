package deachanPJ.deachan.domain.academy.domain.model;

public record Academy(Long id, String name, AcademyStatus status) {

    public boolean isSuspended() {
        return status == AcademyStatus.SUSPENDED;
    }
}
