package deachanPJ.deachan.domain.classroom.domain.model;

import deachanPJ.deachan.domain.classroom.domain.exception.ClassroomErrorCode;
import deachanPJ.deachan.domain.classroom.domain.exception.InvalidLayoutException;
import deachanPJ.deachan.global.error.InvalidField;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 강의실 격자와 칸 목록. 칸은 요청 순서 그대로 보관(오류 위치 cells[i]를 알려 주기 위함) */
public record SeatLayout(int rows, int cols, List<LayoutCell> cells) {

    private static final int MIN_SEATS = 1;
    private static final int MAX_SEATS = 300;
    // 전각·악센트처럼 DB가 같은 글자로 보는 문자를 막아, 중복을 대소문자만 무시하고 비교할 수 있게 함
    private static final Pattern SEAT_NUMBER = Pattern.compile("[A-Za-z0-9-]{1,20}");

    public SeatLayout {
        cells = List.copyOf(cells);
    }

    public List<LayoutCell> seatCells() {
        return cells.stream().filter(LayoutCell::isSeat).toList();
    }

    /** 배치 규칙 검사. 처음 걸린 규칙 하나로 응답하되, 그 규칙에 걸린 칸은 모두 알림 */
    public void validate() {
        rejectMergedSeats();
        rejectInvalidCells();
        rejectSeatCountOutOfRange();
        rejectDuplicateSeatNumbers();
    }

    private void rejectMergedSeats() {
        List<InvalidField> errors = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            LayoutCell cell = cells.get(i);
            if (cell.isSeat() && (cell.rowSpan() > 1 || cell.colSpan() > 1)) {
                errors.add(cellError(i, "좌석은 합칠 수 없습니다"));
            }
        }
        throwIfAny(ClassroomErrorCode.SEAT_MERGE_NOT_ALLOWED, errors);
    }

    /** 칸당 오류 하나. 격자 밖 → 겹침 → 좌석 번호 없음 → 허용하지 않는 좌석 번호 순서 */
    private void rejectInvalidCells() {
        List<InvalidField> errors = new ArrayList<>();
        Set<Integer> overlapped = findOverlappedCells();
        for (int i = 0; i < cells.size(); i++) {
            LayoutCell cell = cells.get(i);
            if (isOutside(cell)) {
                errors.add(cellError(i, "격자를 벗어납니다"));
            } else if (overlapped.contains(i)) {
                errors.add(cellError(i, "다른 칸과 겹칩니다"));
            } else if (cell.isSeat() && cell.label() == null) {
                errors.add(cellError(i, "좌석 번호가 없습니다"));
            } else if (cell.isSeat() && !SEAT_NUMBER.matcher(cell.label()).matches()) {
                errors.add(cellError(i, "좌석 번호는 영문·숫자·하이픈(-)으로 20자까지 쓸 수 있습니다"));
            }
        }
        throwIfAny(ClassroomErrorCode.INVALID_LAYOUT, errors);
    }

    // row + rowSpan은 아주 큰 row에서 int 범위를 넘으므로 뺄셈으로 비교
    private boolean isOutside(LayoutCell cell) {
        return cell.row() < 1 || cell.col() < 1
                || cell.row() > rows - cell.rowSpan() + 1
                || cell.col() > cols - cell.colSpan() + 1;
    }

    /** 자리마다 먼저 차지한 칸을 기억해 두고, 겹치면 양쪽 칸을 모두 담음 */
    private Set<Integer> findOverlappedCells() {
        Set<Integer> overlapped = new HashSet<>();
        Integer[][] owners = new Integer[rows + 1][cols + 1];
        for (int i = 0; i < cells.size(); i++) {
            LayoutCell cell = cells.get(i);
            if (isOutside(cell)) {
                continue;
            }
            for (int row = cell.row(); row < cell.row() + cell.rowSpan(); row++) {
                for (int col = cell.col(); col < cell.col() + cell.colSpan(); col++) {
                    if (owners[row][col] == null) {
                        owners[row][col] = i;
                    } else {
                        overlapped.add(owners[row][col]);
                        overlapped.add(i);
                    }
                }
            }
        }
        return overlapped;
    }

    private void rejectSeatCountOutOfRange() {
        int count = seatCells().size();
        if (count < MIN_SEATS || count > MAX_SEATS) {
            throwIfAny(ClassroomErrorCode.SEAT_COUNT_OUT_OF_RANGE, List.of(new InvalidField("layout.cells",
                    "좌석 %d개: %d~%d개여야 합니다".formatted(count, MIN_SEATS, MAX_SEATS))));
        }
    }

    /** DB가 a1과 A1을 같은 번호로 보므로 대소문자를 무시하고 비교 */
    private void rejectDuplicateSeatNumbers() {
        Map<String, List<Integer>> indexesByNumber = new LinkedHashMap<>();
        for (int i = 0; i < cells.size(); i++) {
            if (cells.get(i).isSeat()) {
                indexesByNumber.computeIfAbsent(
                        cells.get(i).label().toUpperCase(Locale.ROOT), key -> new ArrayList<>()).add(i);
            }
        }
        List<Integer> duplicated = indexesByNumber.values().stream()
                .filter(indexes -> indexes.size() > 1)
                .flatMap(List::stream)
                .toList();
        if (duplicated.isEmpty()) {
            return;
        }
        List<InvalidField> errors = duplicated.stream()
                .map(i -> cellError(i, cells.get(i).label() + "번 좌석 번호가 중복됩니다"))
                .toList();
        throw new InvalidLayoutException(ClassroomErrorCode.DUPLICATE_SEAT_NUMBER,
                cells.get(duplicated.getFirst()).label() + "번 좌석이 두 개입니다", errors);
    }

    private InvalidField cellError(int index, String reason) {
        LayoutCell cell = cells.get(index);
        return new InvalidField("layout.cells[" + index + "]",
                "%d행 %d열: %s".formatted(cell.row(), cell.col(), reason));
    }

    private void throwIfAny(ClassroomErrorCode errorCode, List<InvalidField> errors) {
        if (!errors.isEmpty()) {
            throw new InvalidLayoutException(errorCode, errorCode.getMessage(), errors);
        }
    }
}
