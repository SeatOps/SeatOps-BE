package deachanPJ.deachan.sample.classroom.presentation.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record SampleClassroomRequest(
        @NotBlank(message = "강의실 이름을 입력해 주세요") String name,
        @Min(value = 1, message = "1 이상이어야 합니다") Integer capacity
) {
}
