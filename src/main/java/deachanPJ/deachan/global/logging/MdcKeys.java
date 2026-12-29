package deachanPJ.deachan.global.logging;

/** 모든 로그 줄에 자동으로 붙는 값. 로그 메시지에 다시 쓰지 않는다. */
public final class MdcKeys {

    public static final String TRACE_ID = "traceId";
    public static final String METHOD = "method";
    public static final String REQUEST_URI = "requestURI";
    public static final String CLIENT_IP = "clientIp";
    public static final String USER_ID = "userId";
    public static final String ACADEMY_ID = "academyId";

    private MdcKeys() {
    }
}
