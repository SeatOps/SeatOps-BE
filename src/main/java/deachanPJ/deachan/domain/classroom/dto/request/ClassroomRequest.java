package deachanPJ.deachan.domain.classroom.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ClassroomRequest(
        @NotBlank(message = "강의실 이름은 필수입니다.")
        String name,    // 예: "601호"

        @Min(value = 1, message = "좌석 수는 최소 1개 이상이어야 합니다.")
        int totalSeat   // 예: 30
) {}
