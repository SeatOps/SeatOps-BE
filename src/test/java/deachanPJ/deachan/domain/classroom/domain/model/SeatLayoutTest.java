package deachanPJ.deachan.domain.classroom.domain.model;

import deachanPJ.deachan.domain.classroom.domain.exception.InvalidLayoutException;
import deachanPJ.deachan.global.error.InvalidField;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class SeatLayoutTest {

    @Test
    @DisplayName("좌석 합치기는 다른 규칙보다 먼저 거절한다")
    void merge_beforeOtherRules() {
        InvalidLayoutException e = validate(9, 9,
                new LayoutCell(1, 1, CellType.SEAT, "1", 2, 1),
                cell(10, 1, CellType.AISLE, null));

        assertThat(code(e)).isEqualTo("SEAT_MERGE_NOT_ALLOWED");
        assertThat(errors(e)).containsExactly(
                new InvalidField("layout.cells[0]", "1행 1열: 좌석은 합칠 수 없습니다"));
    }

    @Test
    @DisplayName("겹친 칸, 격자 밖 칸, 번호 없는 좌석을 한 번에 모두 알려 준다")
    void invalid_listsAllCells() {
        InvalidLayoutException e = validate(9, 9,
                new LayoutCell(8, 3, CellType.TV, "TV", 1, 3),
                cell(8, 5, CellType.AISLE, null),
                cell(10, 1, CellType.SEAT, "1"),
                cell(1, 1, CellType.SEAT, "  "));

        assertThat(code(e)).isEqualTo("INVALID_LAYOUT");
        assertThat(errors(e)).containsExactly(
                new InvalidField("layout.cells[0]", "8행 3열: 다른 칸과 겹칩니다"),
                new InvalidField("layout.cells[1]", "8행 5열: 다른 칸과 겹칩니다"),
                new InvalidField("layout.cells[2]", "10행 1열: 격자를 벗어납니다"),
                new InvalidField("layout.cells[3]", "1행 1열: 좌석 번호가 없습니다"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"é1", "１", "が1", "①", "가1", "1 2", "A_1", "123456789012345678901"})
    @DisplayName("영문·숫자·하이픈이 아닌 글자가 있거나 20자를 넘는 좌석 번호는 거절한다")
    void seatNumber_notAllowed(String number) {
        InvalidLayoutException e = validate(9, 9, cell(1, 1, CellType.SEAT, number));

        assertThat(code(e)).isEqualTo("INVALID_LAYOUT");
        assertThat(errors(e)).containsExactly(new InvalidField("layout.cells[0]",
                "1행 1열: 좌석 번호는 영문·숫자·하이픈(-)으로 20자까지 쓸 수 있습니다"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"12", "A1", "A-1", "12345678901234567890"})
    @DisplayName("영문·숫자·하이픈으로 된 20자 이하 좌석 번호는 통과한다")
    void seatNumber_allowed(String number) {
        assertThatCode(() -> new SeatLayout(9, 9, List.of(cell(1, 1, CellType.SEAT, number))).validate())
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("전각 공백뿐인 좌석 번호도 비어 있는 것으로 본다")
    void fullWidthSpaceLabel_isInvalidLayout() {
        InvalidLayoutException e = validate(9, 9, cell(1, 1, CellType.SEAT, "\u3000"));

        assertThat(errors(e)).containsExactly(
                new InvalidField("layout.cells[0]", "1행 1열: 좌석 번호가 없습니다"));
    }

    @Test
    @DisplayName("아주 큰 행 번호도 넘침 없이 격자 밖으로 본다")
    void hugeRow_isInvalidLayout() {
        InvalidLayoutException e = validate(9, 9,
                new LayoutCell(Integer.MAX_VALUE, 1, CellType.WALL, null, 30, 1));

        assertThat(code(e)).isEqualTo("INVALID_LAYOUT");
    }

    @Test
    @DisplayName("0행과 0열은 격자 밖이다")
    void zeroIndex_isInvalidLayout() {
        InvalidLayoutException e = validate(9, 9,
                cell(0, 1, CellType.SEAT, "1"), cell(1, 0, CellType.SEAT, "2"));

        assertThat(errors(e)).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 300})
    @DisplayName("좌석 1석과 300석은 통과한다")
    void seatCount_inRange(int count) {
        assertThatCode(() -> new SeatLayout(30, 30, seats(count)).validate()).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 301})
    @DisplayName("좌석 0석과 301석은 거절한다")
    void seatCount_outOfRange(int count) {
        InvalidLayoutException e = validate(30, 30, seats(count).toArray(LayoutCell[]::new));

        assertThat(code(e)).isEqualTo("SEAT_COUNT_OUT_OF_RANGE");
        assertThat(errors(e)).containsExactly(
                new InvalidField("layout.cells", "좌석 " + count + "개: 1~300개여야 합니다"));
    }

    @Test
    @DisplayName("좌석 번호는 대소문자가 달라도 중복이다")
    void duplicate_ignoresCase() {
        InvalidLayoutException e = validate(9, 9,
                cell(1, 1, CellType.SEAT, "A1"), cell(1, 2, CellType.SEAT, "a1"), cell(1, 3, CellType.SEAT, "2"));

        assertThat(code(e)).isEqualTo("DUPLICATE_SEAT_NUMBER");
        assertThat(e.getMessage()).isEqualTo("A1번 좌석이 두 개입니다");
        assertThat(errors(e)).extracting(InvalidField::field)
                .containsExactly("layout.cells[0]", "layout.cells[1]");
    }

    @Test
    @DisplayName("비좌석 칸은 합칠 수 있고 격자 끝까지 닿아도 되며 문구도 자유롭다")
    void valid_mergedNonSeatOnEdge() {
        SeatLayout layout = new SeatLayout(9, 9, List.of(
                new LayoutCell(9, 7, CellType.TV, "앞쪽 TV", 1, 3), cell(1, 1, CellType.SEAT, "1")));

        assertThatCode(layout::validate).doesNotThrowAnyException();
    }

    private static LayoutCell cell(int row, int col, CellType type, String label) {
        return new LayoutCell(row, col, type, label, 1, 1);
    }

    private static List<LayoutCell> seats(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> cell(i / 30 + 1, i % 30 + 1, CellType.SEAT, String.valueOf(i + 1)))
                .toList();
    }

    private static InvalidLayoutException validate(int rows, int cols, LayoutCell... cells) {
        InvalidLayoutException e = catchThrowableOfType(InvalidLayoutException.class,
                () -> new SeatLayout(rows, cols, List.of(cells)).validate());
        assertThat(e).isNotNull();
        return e;
    }

    private static String code(InvalidLayoutException e) {
        return e.getErrorCode().getCode();
    }

    @SuppressWarnings("unchecked")
    private static List<InvalidField> errors(InvalidLayoutException e) {
        return (List<InvalidField>) e.getDetails().get("errors");
    }
}
