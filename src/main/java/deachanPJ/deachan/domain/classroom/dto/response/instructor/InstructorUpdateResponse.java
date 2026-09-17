package deachanPJ.deachan.domain.classroom.dto.response.instructor;

import deachanPJ.deachan.domain.classroom.entity.Instructor;
import lombok.Builder;

@Builder
public record InstructorUpdateResponse(
        Long instructorId,
        String updatedName, // 바뀐 이름
        String message
) {
    public static InstructorUpdateResponse from(Instructor entity, String message) {
        return InstructorUpdateResponse.builder()
                .instructorId(entity.getId())
                .updatedName(entity.getName())
                .message(message)
                .build();
    }
}
