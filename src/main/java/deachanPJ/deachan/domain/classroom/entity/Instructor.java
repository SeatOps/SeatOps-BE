package deachanPJ.deachan.domain.classroom.entity;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
@Table(name = "instructor")
public class Instructor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name; // 강사 이름

    @Builder
    public Instructor(String name) {
        this.name = name;
    }

    public void updateName(String name) {
        this.name = name; //강사 이름 수정
    }
}
