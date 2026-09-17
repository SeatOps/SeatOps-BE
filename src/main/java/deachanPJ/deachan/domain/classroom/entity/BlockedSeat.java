package deachanPJ.deachan.domain.classroom.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
@Table(name = "blocked_seat")
public class BlockedSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Lecture lecture;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Seat seat;

    @Column(name = "seat_number")
    private String seatNumber;

    public BlockedSeat(Lecture lecture, Seat seat) {
        this.lecture = lecture;
        this.seat = seat;
        this.seatNumber = seat.getSeatNumber();
    }
}
