package deachanPJ.deachan.domain.classroom.entity;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "lecture")
@Getter
@NoArgsConstructor
public class Lecture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;          // lecture_id

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "classroom_id", nullable = false)
    private Classroom classroom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id", nullable = false)
    private Instructor instructor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    // 수업 시작 시간
    private LocalDateTime startTime;
    // 수업 종료 시간
    private LocalDateTime endTime;
    // 예약 시작 시간
    private LocalDateTime reservationOpenAt;
    // 예약 마감 시잔
    private LocalDateTime reservationCloseAt;
    // 예약 생성 시간
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @Builder
    public Lecture(
            Classroom classroom,
            Instructor instructor,
            Subject subject,
            LocalDateTime startTime,
            LocalDateTime endTime,
            LocalDateTime reservationOpenAt,
            LocalDateTime reservationCloseAt
    ) {
        this.classroom = classroom;
        this.instructor = instructor;
        this.subject = subject;
        this.startTime = startTime;
        this.endTime = endTime;
        this.reservationOpenAt = reservationOpenAt;
        this.reservationCloseAt = reservationCloseAt;
        this.createdDate = LocalDateTime.now();
    }

    public void update(Classroom classroom, Instructor instructor, Subject subject,
                       LocalDateTime startTime, LocalDateTime endTime,
                       LocalDateTime reservationOpenAt, LocalDateTime reservationCloseAt) {
        this.classroom = classroom;
        this.instructor = instructor;
        this.subject = subject;
        this.startTime = startTime;
        this.endTime = endTime;
        this.reservationOpenAt = reservationOpenAt;
        this.reservationCloseAt = reservationCloseAt;
    }

}
