package deachanPJ.deachan.domain.user.domain.repository;

/** 학원 컨텍스트에서 필요한 값만 조회 */
public interface AcademyReader {

    /** 학원이 없으면 NotFoundException */
    String getName(Long academyId);
}