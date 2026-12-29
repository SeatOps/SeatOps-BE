package deachanPJ.deachan.domain.academy.domain.model;

import java.time.LocalDateTime;

public record AcademySummary(
        Long id, String name, AcademyStatus status, long adminCount, LocalDateTime createdAt
) {

}
