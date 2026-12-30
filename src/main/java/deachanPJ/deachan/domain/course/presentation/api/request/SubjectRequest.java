package deachanPJ.deachan.domain.course.presentation.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 과목 등록·수정 본문. 앞뒤 공백은 지우고 검사한다. */
public record SubjectRequest(
        @NotBlank(message = "과목명을 입력해주세요")
        @Size(max = 30, message = "과목명은 30자 이하로 입력해주세요")
        String name
) {
    public SubjectRequest {
        if (name != null) {
            name = name.trim();
        }
    }
}
