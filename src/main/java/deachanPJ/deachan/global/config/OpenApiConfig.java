package deachanPJ.deachan.global.config;

import deachanPJ.deachan.global.error.GlobalApiErrorResponse;
import deachanPJ.deachan.global.security.LoginUser;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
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
    private static final String ERROR_SCHEMA = "GlobalApiErrorResponse";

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

    /**
     * springdoc은 @ApiResponse로 적은 404·409에도 메서드 반환 타입(성공 응답)을 붙인다.
     * 실패 응답은 모두 GlobalApiErrorResponse 모양이므로 4xx·5xx는 그 모양으로 바꾼다.
     */
    @Bean
    public OpenApiCustomizer errorResponseCustomizer() {
        return openApi -> {
            ModelConverters.getInstance().read(GlobalApiErrorResponse.class)
                    .forEach(openApi.getComponents()::addSchemas);
            Content errorContent = new Content().addMediaType(org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + ERROR_SCHEMA)));
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().values().forEach(path -> path.readOperations().forEach(operation -> {
                if (operation.getResponses() == null) {
                    return;
                }
                operation.getResponses().forEach((code, response) -> {
                    if (code.startsWith("4") || code.startsWith("5")) {
                        response.setContent(errorContent);
                    }
                });
            }));
        };
    }
}
