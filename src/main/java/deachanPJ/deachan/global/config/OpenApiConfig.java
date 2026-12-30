package deachanPJ.deachan.global.config;

import deachanPJ.deachan.global.security.LoginUser;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI(/swagger-ui.html) 설정. 운영(prod)에서는 application-prod.yml에서 꺼 둔다.
 * 로그인 API로 받은 accessToken을 화면 오른쪽 위 Authorize에 넣으면 모든 요청에 Bearer 헤더가 붙는다.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    static {
        // @CurrentUser LoginUser는 토큰에서 채운다. 문서에 파라미터로 나오면 academyId를 직접 넣는 API처럼 보인다
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(LoginUser.class);
    }

    @Bean
    public OpenAPI seatOpsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("SeatOps API")
                        .description("""
                                착콩 좌석 예약 서비스 백엔드 API.
                                실패 응답은 모두 { timestamp, status, code, message, traceId, details } 모양이다.
                                API마다 적지 않은 공통 실패: 400 INVALID_INPUT(입력값), 401(로그인 필요), 403(권한 없음).
                                자세한 규칙은 옵시디언 API 명세서를 본다.""")
                        .version("v1"))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("POST /api/auth/login 응답의 accessToken")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
