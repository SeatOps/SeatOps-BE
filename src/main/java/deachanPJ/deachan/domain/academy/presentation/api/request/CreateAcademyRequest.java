package deachanPJ.deachan.domain.academy.presentation.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAcademyRequest(
        @NotBlank(message = "학원 이름을 입력해주세요")
        @Size(max = 50, message = "학원 이름은 50자 이하로 입력해주세요")
        String name
) {
    public CreateAcademyRequest {
        if (name != null) {
            name = name.trim();
        }
    }
}
