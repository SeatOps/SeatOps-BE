package deachanPJ.deachan.domain.course.presentation.api.response;

import deachanPJ.deachan.domain.course.domain.model.SubjectSummary;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record SubjectListResponse(List<Item> subjects) {

    public static SubjectListResponse from(List<SubjectSummary> summaries) {
        return new SubjectListResponse(summaries.stream()
                .map(s -> new Item(s.subjectId(), s.name(), s.courseCount()))
                .toList());
    }

    public record Item(
            Long subjectId,
            String name,
            @Schema(description = "삭제되지 않은 수업명 수. 0이어야 과목을 삭제할 수 있다")
            int courseCount
    ) {
    }
}
