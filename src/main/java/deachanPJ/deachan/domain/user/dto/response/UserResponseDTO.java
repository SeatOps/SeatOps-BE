package deachanPJ.deachan.domain.user.dto.response;

public record UserResponseDTO( // 내 정보 조회 용 DTO
        String username, // 아이디
        Boolean social, // 소셜 여부
        String nickname, // 이름
        String attendanceNumber, // 출결번호
        String parentPhoneNumber, // 부모님 번호
        String roleType) // 롤 타입
{}
