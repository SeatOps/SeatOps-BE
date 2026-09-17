package deachanPJ.deachan.domain.classroom.dto.request;

public class ReserveRequest {
    private Long lectureId;
    private String seatNumber;

    public Long getLectureId() { return lectureId; }
    public String getSeatNumber() { return seatNumber; }
}
//json 코드 받아서 매핑해주는 클래스