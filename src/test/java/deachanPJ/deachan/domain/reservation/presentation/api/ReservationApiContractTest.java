package deachanPJ.deachan.domain.reservation.presentation.api;

import deachanPJ.deachan.domain.reservation.application.usecase.ReserveSeatCommand;
import deachanPJ.deachan.domain.reservation.application.usecase.ReserveSeatUseCase;
import deachanPJ.deachan.domain.reservation.domain.exception.ReservationErrorCode;
import deachanPJ.deachan.domain.reservation.domain.model.Reservation;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReservationController.class)
class ReservationApiContractTest extends WebMvcTestSupport {

    @MockitoBean ReserveSeatUseCase useCase;

    @Test
    void createsWithDocumentedBody() throws Exception {
        given(useCase.reserve(new ReserveSeatCommand(7L, 72L, 300L, 5012L)))
                .willReturn(new Reservation(9001L, 7L, 300L, 72L, 77L, 5012L,
                        "12", LocalDateTime.of(2026, 12, 19, 3, 0)));

        mockMvc.perform(post("/api/me/reservations")
                        .header("Authorization", bearer(tokens.student(72L, 7L)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":300,\"seatId\":5012}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reservationId").value(9001))
                .andExpect(jsonPath("$.sessionId").value(300))
                .andExpect(jsonPath("$.seatId").value(5012))
                .andExpect(jsonPath("$.seatNumber").value("12"))
                .andExpect(jsonPath("$.reservedAt").value("2026-12-19T03:00:00"));
    }

    @Test
    void rejectsInvalidInputAndWrongRole() throws Exception {
        mockMvc.perform(post("/api/me/reservations")
                        .header("Authorization", bearer(tokens.student(72L, 7L)))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.details.errors.length()").value(2));
        mockMvc.perform(post("/api/me/reservations")
                        .header("Authorization", bearer(tokens.academyAdmin(71L, 7L)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":300,\"seatId\":5012}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        verifyNoInteractions(useCase);
    }

    @Test
    void domainConflictUsesCommonErrorShape() throws Exception {
        given(useCase.reserve(new ReserveSeatCommand(7L, 72L, 300L, 5012L)))
                .willThrow(new ConflictException(ReservationErrorCode.SEAT_ALREADY_RESERVED));

        mockMvc.perform(post("/api/me/reservations")
                        .header("Authorization", bearer(tokens.student(72L, 7L)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":300,\"seatId\":5012}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEAT_ALREADY_RESERVED"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(jsonPath("$.details").isMap());
    }
}
