package deachanPJ.deachan.domain.academy.presentation.api.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySummary;

import java.time.LocalDateTime;
import java.util.List;

public record AcademyListResponse(
        List<Item> academies
) {

    public record Item(
            Long academyId,
            String name,
            String status,
            long adminCount,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
            LocalDateTime createdAt
    ) {
    }
        public static AcademyListResponse from(List<AcademySummary> summaries) {
            return new AcademyListResponse(summaries.stream()
                    .map(s -> new Item(s.id(), s.name(), s.status().name(), s.adminCount(),
                            s.createdAt())).toList());

        }
    }
