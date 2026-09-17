package deachanPJ.deachan.domain.classroom.dto.response.seat;

import deachanPJ.deachan.domain.classroom.entity.Seat;
import lombok.Builder;

@Builder
public record SeatStatusResponse(
        Long seatId,       // 프론트가 예약 요청할 때 쓸 ID
        String seatNumber, // 화면에 보여줄 번호 (예: "601호-1")
        String status    // "AVAILABLE", "RESERVED", "BLOCKED"
) {
    public static SeatStatusResponse from(Seat seat, String status) {
        return SeatStatusResponse.builder()
                .seatId(seat.getId())
                .seatNumber(seat.getSeatNumber())
                .status(status)
                .build();
    }
}
