package deachanPJ.deachan.domain.auth.presentation.api.response;

import deachanPJ.deachan.global.security.Role;

public record LoginResponse(String accessToken, Role role) {
}
