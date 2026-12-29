package deachanPJ.deachan.global.security;

import lombok.Getter;

@Getter
public class InvalidTokenException extends RuntimeException {

    private final TokenFailure failure;

    public InvalidTokenException(TokenFailure failure) {
        super(failure.name());
        this.failure = failure;
    }
}
