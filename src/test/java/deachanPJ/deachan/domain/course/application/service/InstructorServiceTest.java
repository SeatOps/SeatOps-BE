package deachanPJ.deachan.domain.course.application.service;

import deachanPJ.deachan.domain.course.domain.exception.InstructorErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import deachanPJ.deachan.domain.course.domain.repository.InstructorRepository;
import deachanPJ.deachan.global.error.ConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class InstructorServiceTest {

    static final long ACADEMY_ID = 7L;

    @Mock
    InstructorRepository instructorRepository;

    InstructorService service;

    @BeforeEach
    void setUp() {
        service = new InstructorService(instructorRepository);
    }

    @Test
    @DisplayName("등록하면 학원 ID를 붙여 저장하고 저장 결과를 돌려준다")
    void register_saves() {
        Instructor saved = new Instructor(1L, ACADEMY_ID, "신영균");
        given(instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균"))).willReturn(saved);

        assertThat(service.register(ACADEMY_ID, "신영균")).isEqualTo(saved);
    }

    @Test
    @DisplayName("같은 학원에 같은 이름이 있으면 저장소의 409를 그대로 돌려준다")
    void register_duplicated_conflict() {
        given(instructorRepository.save(Instructor.create(ACADEMY_ID, "신영균")))
                .willThrow(new ConflictException(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED));

        assertThatThrownBy(() -> service.register(ACADEMY_ID, "신영균"))
                .isInstanceOfSatisfying(ConflictException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED);
                    assertThat(e.getMessage()).isEqualTo("이미 등록된 강사입니다");
                });
    }

    @Test
    @DisplayName("목록은 저장소 결과를 그대로 돌려준다")
    void findAll_returnsSummaries() {
        List<InstructorSummary> summaries = List.of(new InstructorSummary(1L, "신영균", 2));
        given(instructorRepository.findSummaries(ACADEMY_ID)).willReturn(summaries);

        assertThat(service.findAll(ACADEMY_ID)).isEqualTo(summaries);
    }
}
