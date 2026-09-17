package deachanPJ.deachan.domain.classroom.entity;

import deachanPJ.deachan.domain.user.entity.UserEntity;
import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "reservation",
        uniqueConstraints = {
                // 특정 강의의 특정 좌석은 하나만 존재 (좌석 중복 방지)
                @UniqueConstraint(
                        name = "uk_lecture_seat",
                        columnNames = {"lecture_id", "seat_id"}
                ),
                // 특정 강의에 특정 유저는 한 번만 예약 가능 (중복 가입 방지)
                @UniqueConstraint(
                        name = "uk_lecture_user",
                        columnNames = {"lecture_id", "user_id"}
                )


        }
)
@NoArgsConstructor
@Getter
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;   // reservation_id

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user; // UserEntity의 userId

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lecture_id", nullable = false)
    private Lecture lecture;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seat_id", nullable = false)
    private Seat seat;

    // [추가] 실제 좌석 번호를 기록으로 남김 (예: "601호-10")
    @Column(name = "seat_number", nullable = false)
    private String seatNumber;

    @Column(nullable = false)
    private LocalDateTime reservedAt;

    @Builder // 생성자에만 적용
    public Reservation(UserEntity user, Lecture lecture, Seat seat) {
        this.user = user;
        this.lecture = lecture;
        this.seat = seat;
        this.reservedAt = LocalDateTime.now(); // 여기서 자동으로 시간 설정!
        // [추가] 생성 시점에 Seat 객체에서 좌석 번호를 가져와 저장합니다.
        this.seatNumber = seat.getSeatNumber();
        this.reservedAt = LocalDateTime.now();
    }
    //좌석 수정 위함
    public void updateSeat(Seat seat) {
        this.seat = seat;
        this.seatNumber = seat.getSeatNumber();
    }

}
