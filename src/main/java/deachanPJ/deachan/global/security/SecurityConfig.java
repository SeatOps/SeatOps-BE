package deachanPJ.deachan.global.security;

import deachanPJ.deachan.global.error.ErrorResponseFactory;
import deachanPJ.deachan.global.logging.TraceIdFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * 여기서는 "공개 API만 열고 나머지는 로그인 필수"까지만 정한다.
 * 역할 검사는 컨트롤러 메서드의 @PreAuthorize가 한다(빠뜨리면 ArchUnit 테스트가 실패).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http, JwtTokenProvider jwtTokenProvider, ErrorResponseFactory errorResponseFactory)
            throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 톰캣이 넘긴 /error 응답. 막으면 원래 오류가 401로 바뀐다
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // 로그아웃은 액세스 토큰이 만료된 뒤에도 할 수 있게 리프레시 쿠키로만 판단한다
                        .requestMatchers(HttpMethod.POST,
                                "/api/auth/login", "/api/auth/token/refresh", "/api/auth/logout",
                                "/api/auth/email-codes", "/api/auth/email-codes/verify",
                                "/api/auth/find-login-id", "/api/auth/password-reset").permitAll()
                        // prometheus는 서버 내부의 Alloy가 읽는다. 외부 /actuator/* 는 Caddy가 403으로 막는다
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/prometheus").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/join-codes/{joinCode}").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/admin-invitations/accept").permitAll()
                        // API 문서 화면과 문서 JSON만 연다. 운영은 springdoc을 꺼 두어 404다
                        .requestMatchers(HttpMethod.GET,
                                "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(new RestAuthenticationEntryPoint(errorResponseFactory))
                        .accessDeniedHandler(new RestAccessDeniedHandler(errorResponseFactory)))
                .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(allowedOrigins);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("*"));
        cors.setExposedHeaders(List.of(TraceIdFilter.TRACE_ID_HEADER));
        cors.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
