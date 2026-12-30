package deachanPJ.deachan.domain.classroom.presentation.api.request;

import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomCommand;
import deachanPJ.deachan.domain.classroom.domain.model.CellType;
import deachanPJ.deachan.domain.classroom.domain.model.LayoutCell;
import deachanPJ.deachan.domain.classroom.domain.model.SeatLayout;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 값의 형식만 검사. 겹침·좌석 수 같은 배치 규칙은 SeatLayout 담당 */
public record CreateClassroomRequest(
        @NotBlank(message = "강의실 이름을 입력해주세요")
        @Size(max = 50, message = "강의실 이름은 50자 이하로 입력해주세요")
        String name,

        @NotNull(message = "배치를 입력해주세요")
        @Valid
        LayoutRequest layout
) {

    public CreateClassroomRequest {
        if (name != null) {
            name = name.strip();
        }
    }

    public CreateClassroomCommand toCommand(Long academyId) {
        return new CreateClassroomCommand(academyId, name, layout.toLayout());
    }

    public record LayoutRequest(
            @NotNull(message = "행 수를 입력해주세요")
            @Min(value = 1, message = "행 수는 1~30이어야 합니다")
            @Max(value = 30, message = "행 수는 1~30이어야 합니다")
            Integer rows,

            @NotNull(message = "열 수를 입력해주세요")
            @Min(value = 1, message = "열 수는 1~30이어야 합니다")
            @Max(value = 30, message = "열 수는 1~30이어야 합니다")
            Integer cols,

            @NotNull(message = "칸 목록을 입력해주세요")
            @Size(max = 900, message = "칸은 900개 이하여야 합니다")
            List<@NotNull(message = "칸 정보가 비어 있습니다") @Valid CellRequest> cells
    ) {

        private SeatLayout toLayout() {
            return new SeatLayout(rows, cols, cells.stream().map(CellRequest::toCell).toList());
        }
    }

    public record CellRequest(
            @NotNull(message = "행을 입력해주세요")
            Integer row,

            @NotNull(message = "열을 입력해주세요")
            Integer col,

            @NotNull(message = "칸 유형을 입력해주세요")
            CellType type,

            @Size(max = 20, message = "좌석 번호와 표시 문구는 20자 이하로 입력해주세요")
            String label,

            @Min(value = 1, message = "합칠 행 수는 1~30이어야 합니다")
            @Max(value = 30, message = "합칠 행 수는 1~30이어야 합니다")
            Integer rowSpan,

            @Min(value = 1, message = "합칠 열 수는 1~30이어야 합니다")
            @Max(value = 30, message = "합칠 열 수는 1~30이어야 합니다")
            Integer colSpan
    ) {

        // span을 보내지 않으면 한 칸
        private LayoutCell toCell() {
            return new LayoutCell(row, col, type, label,
                    rowSpan == null ? 1 : rowSpan, colSpan == null ? 1 : colSpan);
        }
    }
}
