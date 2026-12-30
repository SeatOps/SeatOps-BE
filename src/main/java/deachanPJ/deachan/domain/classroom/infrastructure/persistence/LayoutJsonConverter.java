package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import deachanPJ.deachan.domain.classroom.domain.model.CellType;
import deachanPJ.deachan.domain.classroom.domain.model.LayoutCell;
import deachanPJ.deachan.domain.classroom.domain.model.SeatLayout;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

/** 배치 ↔ 표준 JSON. 같은 배치면 칸 순서나 생략 방식이 달라도 항상 같은 문자열과 해시 */
@Component
public class LayoutJsonConverter {

    // 앱의 JSON 설정이 바뀌어도 해시가 달라지지 않도록 기본 매퍼 사용
    private final JsonMapper jsonMapper = JsonMapper.shared();

    public String toJson(SeatLayout layout) {
        List<CellJson> cells = layout.cells().stream()
                .sorted(Comparator.comparingInt(LayoutCell::row).thenComparingInt(LayoutCell::col))
                .map(CellJson::from)
                .toList();
        return jsonMapper.writeValueAsString(new LayoutJson(layout.rows(), layout.cols(), cells));
    }

    public SeatLayout fromJson(String json) {
        LayoutJson layout = jsonMapper.readValue(json, LayoutJson.class);
        return new SeatLayout(layout.rows(), layout.cols(),
                layout.cells().stream().map(CellJson::toCell).toList());
    }

    /** toJson 결과로만 계산. DB에서 읽은 JSON은 MySQL이 속성 순서를 바꾸므로 사용 금지 */
    public String hash(String json) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(json.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다", e);
        }
    }

    // Jackson 3은 속성을 알파벳순으로 정렬하므로 순서를 직접 고정
    @JsonPropertyOrder({"rows", "cols", "cells"})
    private record LayoutJson(int rows, int cols, List<CellJson> cells) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonPropertyOrder({"row", "col", "type", "label", "rowSpan", "colSpan"})
    private record CellJson(int row, int col, CellType type, String label, Integer rowSpan, Integer colSpan) {

        private static CellJson from(LayoutCell cell) {
            return new CellJson(cell.row(), cell.col(), cell.type(), cell.label(),
                    cell.rowSpan() == 1 ? null : cell.rowSpan(),
                    cell.colSpan() == 1 ? null : cell.colSpan());
        }

        private LayoutCell toCell() {
            return new LayoutCell(row, col, type, label,
                    rowSpan == null ? 1 : rowSpan, colSpan == null ? 1 : colSpan);
        }
    }
}
