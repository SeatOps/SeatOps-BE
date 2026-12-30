package deachanPJ.deachan.domain.classroom.application.usecase;

import deachanPJ.deachan.domain.classroom.domain.model.SeatLayout;

public record CreateClassroomCommand(Long academyId, String name, SeatLayout layout) {
}
