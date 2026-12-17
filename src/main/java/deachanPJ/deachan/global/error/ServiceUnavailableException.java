package deachanPJ.deachan.global.error;

/** 503. Redis처럼 꼭 필요한 외부 저장소를 쓸 수 없어 요청을 처리하지 못함. */
public class ServiceUnavailableException extends DomainException {

    public ServiceUnavailableException(ErrorCode errorCode, Throwable cause) {
        super(errorCode);
        initCause(cause);
    }
}
