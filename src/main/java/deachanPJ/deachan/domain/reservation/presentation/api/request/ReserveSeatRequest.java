package deachanPJ.deachan.domain.reservation.presentation.api.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ReserveSeatRequest(
        @NotNull(message = "회차는 필수입니다") @Positive(message = "올바른 회차를 선택해 주세요") Long sessionId,
        @NotNull(message = "좌석은 필수입니다") @Positive(message = "올바른 좌석을 선택해 주세요") Long seatId) {
}
