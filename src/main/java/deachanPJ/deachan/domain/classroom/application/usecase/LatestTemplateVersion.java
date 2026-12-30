package deachanPJ.deachan.domain.classroom.application.usecase;

import java.util.Map;

/** 회차 등록에 필요한 값. seatIdsByNumber는 좌석 번호의 대소문자를 구분하지 않고 찾음 */
public record LatestTemplateVersion(Long templateVersionId, Map<String, Long> seatIdsByNumber) {
}
