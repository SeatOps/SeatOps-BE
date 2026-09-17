package deachanPJ.deachan.domain.classroom.entity;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
@Table(name = "subject")
public class Subject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true) // 같은 과목명 중복 방지
    private String name; // 과목명 (예: 자바 기초, 스프링 심화)

    @Builder
    public Subject(String name) {
        this.name = name;
    }

    public void updateName(String name) {
        this.name = name;
    }
}
