package deachanPJ.deachan.domain.classroom.dto.response.lecture;

import deachanPJ.deachan.domain.classroom.entity.Lecture;

public record LectureSeatStatsResponse(
        Long lectureId,
        String lectureName,
        int totalSeats,
        long reservedSeats,
        long availableSeats
) {
    public static LectureSeatStatsResponse of(Lecture lecture,
                                              int totalSeats,
                                              long reservedSeats) {
        long available = totalSeats - reservedSeats;
        return new LectureSeatStatsResponse(
                lecture.getId(),
                lecture.getSubject().getName(),
                totalSeats,
                reservedSeats,
                available
        );
    }
}
