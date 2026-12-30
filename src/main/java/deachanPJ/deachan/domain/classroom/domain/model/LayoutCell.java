package deachanPJ.deachan.domain.classroom.domain.model;

/** 배치의 칸 하나. 행·열은 1부터, label은 좌석이면 좌석 번호이고 그 밖에는 표시 문구 */
public record LayoutCell(int row, int col, CellType type, String label, int rowSpan, int colSpan) {

    // 앞뒤 공백(전각 포함) 제거, 빈 문자열은 없는 값으로 통일
    public LayoutCell {
        if (label != null) {
            label = label.strip();
            if (label.isEmpty()) {
                label = null;
            }
        }
    }

    public boolean isSeat() {
        return type == CellType.SEAT;
    }
}
