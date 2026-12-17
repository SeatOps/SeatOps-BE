package deachanPJ.deachan.domain.auth.application.usecase;

import deachanPJ.deachan.global.security.Role;

public record LoginResult(String accessToken, String refreshToken, Role role) {
}
