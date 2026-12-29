package deachanPJ.deachan.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** 현재 시각은 LocalDateTime.now(clock)으로 얻는다. 서버 시간대와 상관없이 한국 시간이고, 테스트에서 고정할 수 있다. */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
