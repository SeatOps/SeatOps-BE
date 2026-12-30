package deachanPJ.deachan.domain.course.presentation.api.response;

import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record InstructorListResponse(List<Item> instructors) {

    public static InstructorListResponse from(List<InstructorSummary> summaries) {
        return new InstructorListResponse(summaries.stream()
                .map(s -> new Item(s.instructorId(), s.name(), s.courseCount()))
                .toList());
    }

    public record Item(
            Long instructorId,
            String name,
            @Schema(description = "이 강사가 맡은 삭제되지 않은 수업명 수. 0이어야 강사를 삭제할 수 있다")
            int courseCount
    ) {
    }
}
