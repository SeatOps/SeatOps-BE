package deachanPJ.deachan.domain.classroom.dto.response.classroom;

import deachanPJ.deachan.domain.classroom.entity.Classroom;
import lombok.Builder;

@Builder
public record ClassroomResponse(
        Long id,
        String classroomNum,
        int totalSeat,
        String message
) {

    public static ClassroomResponse from(Classroom classroom, String message) {
        return ClassroomResponse.builder()
                .id(classroom.getId())
                .classroomNum(classroom.getName())
                .totalSeat(classroom.getTotalSeat())
                .message(message)
                .build();
    }
}
