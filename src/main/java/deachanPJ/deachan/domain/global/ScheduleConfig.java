package deachanPJ.deachan.domain.global;

import deachanPJ.deachan.domain.jwt.repository.RefreshRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class ScheduleConfig {

    private final RefreshRepository refreshRepository;

    public ScheduleConfig(RefreshRepository refreshRepository) {
        this.refreshRepository = refreshRepository;
    }

    // Refresh 토큰 저장소 8일 지난 토큰 삭제
    @Scheduled(cron = "0 0 3 * * *")
    public void refreshEntityTtlSchedule() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(8);

        // 리포지토리 말고 서비스단에서 처리하는 로직으로 수정하면 더 좋음
        refreshRepository.deleteByCreatedDateBefore(cutoff);
    }
}
