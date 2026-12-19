package deachanPJ.deachan.domain.reservation.application.usecase;

import deachanPJ.deachan.domain.reservation.domain.model.Reservation;

public interface ReserveSeatUseCase {
    Reservation reserve(ReserveSeatCommand command);
}
