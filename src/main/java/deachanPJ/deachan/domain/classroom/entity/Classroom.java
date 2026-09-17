package deachanPJ.deachan.domain.classroom.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "classroom")
public class Classroom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;            // classroom_id

    @Column(nullable = false, length = 100)
    private String name;        // 강의실 호수 (예: 101호)

    @Column(nullable = false)
    private int totalSeat;      // 전체 좌석 수

    protected Classroom() {}

    public Classroom(String name, int totalSeat) {
        this.name = name;
        this.totalSeat = totalSeat;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public int getTotalSeat() { return totalSeat; }

    public void update(String name, int totalSeat) {
        this.name = name;
        this.totalSeat = totalSeat;
    }
}
