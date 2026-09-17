package deachanPJ.deachan.domain.user.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserRequestDTO {

    public interface usernameExistGroup {} // 회원 가입시 username 존재 확인
    public interface attendanceExistGroup {} // 회원 가입시 출결번호 존재 확인
    public interface addGroup {} // 회원 가입시
    public interface passwordGroup {} // 비밀번호 변경시
    public interface updateGroup {} // 회원 수정시
    public interface deleteGroup {} // 회원 삭제시

    // 4~12글자, 영어/숫자 허용 (영어만 써도 됨)
    @NotBlank(groups = {usernameExistGroup.class, addGroup.class, updateGroup.class, deleteGroup.class})
    @Pattern(regexp = "^[a-zA-Z0-9]{4,12}$", message = "영문을 포함해 4~12글자를 입력해주세요.", groups = {usernameExistGroup.class, addGroup.class, updateGroup.class, deleteGroup.class})
    private String username;

    @NotBlank(message = "비밀번호는 필수 입력 값입니다.", groups = {addGroup.class, passwordGroup.class})
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d$@$!%*#?&~^()=+\\-]{8,16}$",
            message = "비밀번호는 영어와 숫자를 포함하여 8~16자리를 입력해주세요.",
            groups = {addGroup.class, passwordGroup.class})
    private String password;

    @NotBlank(groups = {addGroup.class, passwordGroup.class})
    private String passwordConfirm; // 비밀번호 재입력

    @NotBlank(groups = {addGroup.class})
    private String nickname; // 이름

    @NotBlank(groups = {addGroup.class}, message = "출결번호는 필수입니다.")
    @Pattern(regexp = "\\d{4}", groups = {attendanceExistGroup.class, addGroup.class, updateGroup.class}, message = "출결번호는 4자리 숫자여야 합니다.")
    private String attendanceNumber; // 출결 번호

    @NotBlank(groups = {addGroup.class}, message = "부모님 전화번호는 필수입니다.")
    private String parentPhoneNumber; // 학부모 번호
}
