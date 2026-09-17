package deachanPJ.deachan.domain.classroom.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "seat",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_classroom_seat_number",
                        columnNames = {"classroom_id", "seat_number"}
                )
        }
)
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;   // seat_id

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "classroom_id", nullable = false)
    private Classroom classroom;

    @Column(name = "seat_number", nullable = false, length = 20)
    private String seatNumber;  // A-3, 12번 등

    protected Seat() {}

    public Seat(Classroom classroom, String seatNumber) {
        this.classroom = classroom;
        this.seatNumber = seatNumber;
    }

    public Long getId() { return id; }
    public Classroom getClassroom() { return classroom; }
    public String getSeatNumber() { return seatNumber; }

    public void updateSeatNumber(String newSeatNumber) {
        this.seatNumber = newSeatNumber;
    }
}
