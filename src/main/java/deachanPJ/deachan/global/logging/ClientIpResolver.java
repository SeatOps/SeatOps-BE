package deachanPJ.deachan.global.logging;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 접속한 사람의 IP를 정하는 유일한 곳. X-Forwarded-For는 누구나 꾸며 보낼 수 있어 직접 읽지 않는다.
 * 앞단에 프록시를 두면 여기와 server.forward-headers-strategy 설정만 바꾼다.
 */
public final class ClientIpResolver {

    private ClientIpResolver() {
    }

    public static String resolve(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
