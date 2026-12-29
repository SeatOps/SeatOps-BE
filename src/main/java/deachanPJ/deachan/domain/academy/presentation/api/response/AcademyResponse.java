package deachanPJ.deachan.domain.academy.presentation.api.response;

import deachanPJ.deachan.domain.academy.domain.model.Academy;

public record AcademyResponse(Long academyId, String name, String status) {

    public static AcademyResponse from(Academy academy) {
        return new AcademyResponse(
                academy.id(),
                academy.name(),
                academy.status().name()
        );
    }
}
