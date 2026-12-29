package deachanPJ.deachan.domain.auth.infrastructure.redis;

import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.global.error.ServiceUnavailableException;
import org.springframework.dao.DataAccessException;

import java.util.function.Supplier;

/** 인증에 쓰는 Redis 명령은 실패하면 통과시키지 않고 503으로 끝낸다. */
final class RedisFailClosed {

    private RedisFailClosed() {
    }

    static <T> T call(Supplier<T> command) {
        try {
            return command.get();
        } catch (DataAccessException e) {
            throw new ServiceUnavailableException(AuthErrorCode.AUTH_UNAVAILABLE, e);
        }
    }
}
