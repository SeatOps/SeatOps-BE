package deachanPJ.deachan.domain.auth.application.usecase;

import java.time.Duration;

public record AcademySwitchResult(String accessToken, Long academyId, Duration expiresIn) {
}
