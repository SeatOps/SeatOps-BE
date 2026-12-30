package deachanPJ.deachan.domain.classroom.presentation.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import deachanPJ.deachan.domain.classroom.domain.model.CellType;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;

import java.util.List;

/** 배치 칸 하나. 값이 없거나 span이 1이면 응답에서 생략 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LayoutCellResponse(
        int row,
        int col,
        CellType type,
        String label,
        Integer rowSpan,
        Integer colSpan,
        Long seatId
) {

    /** 배치 칸에 좌석 ID를 붙임. 좌석 ID는 배치 JSON이 아니라 좌석 테이블에 있음 */
    static List<LayoutCellResponse> listFrom(TemplateVersion version) {
        return version.layout().cells().stream()
                .map(cell -> new LayoutCellResponse(
                        cell.row(), cell.col(), cell.type(), cell.label(),
                        omitOne(cell.rowSpan()), omitOne(cell.colSpan()),
                        cell.isSeat() ? version.seatIdAt(cell.row(), cell.col()) : null))
                .toList();
    }

    private static Integer omitOne(int span) {
        return span == 1 ? null : span;
    }
}
