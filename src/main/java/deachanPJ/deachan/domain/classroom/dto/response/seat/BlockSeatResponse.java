package deachanPJ.deachan.domain.classroom.dto.response.seat;


import deachanPJ.deachan.domain.classroom.entity.Seat;
import lombok.Builder;

@Builder
public record BlockSeatResponse(
        Long seatId, // 막히거나 해제된 좌석의 식별자
        String seatNumber, // 좌석 번호
        String message
) {
    public static BlockSeatResponse from(Seat seat, String message) {
        return BlockSeatResponse.builder()
                .seatId(seat.getId())
                .seatNumber(seat.getSeatNumber())
                .message(message)
                .build();
    }
}
