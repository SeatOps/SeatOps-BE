package deachanPJ.deachan.domain.classroom.domain.model;

import java.util.List;

/** 좌석 템플릿의 한 버전. 한 번 저장하면 바뀌지 않음 */
public record TemplateVersion(
        Long id,
        Long academyId,
        Long seatTemplateId,
        int versionNo,
        SeatLayout layout,
        List<Seat> seats
) {

    private static final int FIRST_VERSION_NO = 1;

    public TemplateVersion {
        seats = List.copyOf(seats);
    }

    /** 첫 버전. 배치에서 좌석 칸만 골라 예약 가능한 좌석으로 만듦 */
    public static TemplateVersion first(Long academyId, Long seatTemplateId, SeatLayout layout) {
        List<Seat> seats = layout.seatCells().stream()
                .map(cell -> new Seat(null, cell.label(), cell.row(), cell.col()))
                .toList();
        return new TemplateVersion(null, academyId, seatTemplateId, FIRST_VERSION_NO, layout, seats);
    }

    /** 그 칸의 좌석 ID. 좌석이 아니면 null */
    public Long seatIdAt(int row, int col) {
        return seats.stream()
                .filter(seat -> seat.row() == row && seat.col() == col)
                .map(Seat::id)
                .findFirst()
                .orElse(null);
    }
}
