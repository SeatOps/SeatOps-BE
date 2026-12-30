package deachanPJ.deachan.domain.classroom.presentation.api.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import deachanPJ.deachan.domain.classroom.domain.model.ClassroomSummary;

import java.time.LocalDateTime;
import java.util.List;

public record ClassroomListResponse(List<Item> classrooms) {

    public static ClassroomListResponse from(List<ClassroomSummary> summaries) {
        return new ClassroomListResponse(summaries.stream()
                .map(s -> new Item(s.classroomId(), s.name(), s.rows(), s.cols(),
                        s.seatCount(), s.versionNo(), s.updatedAt()))
                .toList());
    }

    public record Item(
            Long classroomId,
            String name,
            int rows,
            int cols,
            int seatCount,
            int versionNo,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
            LocalDateTime updatedAt
    ) {
    }
}
