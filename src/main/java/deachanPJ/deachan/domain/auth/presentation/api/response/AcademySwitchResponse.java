package deachanPJ.deachan.domain.auth.presentation.api.response;

import deachanPJ.deachan.domain.auth.application.usecase.AcademySwitchResult;

public record AcademySwitchResponse(String accessToken, Long academyId, long expiresInSeconds) {

    public static AcademySwitchResponse from(AcademySwitchResult result) {
        return new AcademySwitchResponse(result.accessToken(), result.academyId(), result.expiresIn().toSeconds());
    }
}
