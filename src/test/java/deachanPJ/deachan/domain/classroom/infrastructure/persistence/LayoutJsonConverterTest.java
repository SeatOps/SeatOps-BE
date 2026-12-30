package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import deachanPJ.deachan.domain.classroom.domain.model.CellType;
import deachanPJ.deachan.domain.classroom.domain.model.LayoutCell;
import deachanPJ.deachan.domain.classroom.domain.model.SeatLayout;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LayoutJsonConverterTest {

    private final LayoutJsonConverter converter = new LayoutJsonConverter();

    @Test
    @DisplayName("칸을 행·열 순으로 정렬하고 빈 값과 span 1을 뺀 표준 JSON을 만든다")
    void toJson_isCanonical() {
        SeatLayout layout = new SeatLayout(2, 3, List.of(
                new LayoutCell(2, 1, CellType.TV, "TV", 1, 3),
                new LayoutCell(1, 1, CellType.SEAT, "1", 1, 1)));

        assertThat(converter.toJson(layout)).isEqualTo("{\"rows\":2,\"cols\":3,\"cells\":["
                + "{\"row\":1,\"col\":1,\"type\":\"SEAT\",\"label\":\"1\"},"
                + "{\"row\":2,\"col\":1,\"type\":\"TV\",\"label\":\"TV\",\"colSpan\":3}]}");
    }

    @Test
    @DisplayName("빈 문구를 보낸 배치와 생략한 배치는 해시가 같다")
    void emptyLabelAndSpan1_sameHash() {
        String emptyLabel = converter.toJson(aisle(""));
        String noLabel = converter.toJson(aisle(null));

        assertThat(emptyLabel).isEqualTo(noLabel);
        assertThat(converter.hash(emptyLabel)).isEqualTo(converter.hash(noLabel)).matches("[0-9a-f]{64}");
    }

    private static SeatLayout aisle(String label) {
        return new SeatLayout(1, 1, List.of(new LayoutCell(1, 1, CellType.AISLE, label, 1, 1)));
    }
}
