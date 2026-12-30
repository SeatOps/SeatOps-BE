package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import deachanPJ.deachan.domain.classroom.domain.exception.ClassroomErrorCode;
import deachanPJ.deachan.domain.classroom.domain.exception.InvalidLayoutException;
import deachanPJ.deachan.domain.classroom.domain.model.Seat;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;
import deachanPJ.deachan.domain.classroom.domain.repository.TemplateVersionRepository;
import deachanPJ.deachan.global.error.InvalidField;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** 버전과 그 좌석을 한 묶음으로 저장·조회 */
@Repository
@RequiredArgsConstructor
public class TemplateVersionRepositoryAdapter implements TemplateVersionRepository {

    private final SpringDataTemplateVersionRepository springDataTemplateVersionRepository;
    private final SpringDataSeatRepository springDataSeatRepository;
    private final ClassroomPersistenceMapper mapper;
    private final LayoutJsonConverter layoutJsonConverter;

    @Override
    public TemplateVersion save(TemplateVersion version) {
        String layoutJson = layoutJsonConverter.toJson(version.layout());
        TemplateVersionJpaEntity saved = springDataTemplateVersionRepository.saveAndFlush(
                TemplateVersionJpaEntity.builder()
                        .academyId(version.academyId())
                        .seatTemplateId(version.seatTemplateId())
                        .versionNo(version.versionNo())
                        .layoutJson(layoutJson)
                        .contentHash(layoutJsonConverter.hash(layoutJson))
                        .rowCount(version.layout().rows())
                        .colCount(version.layout().cols())
                        .seatCount(version.seats().size())
                        .build());
        return toDomain(saved, saveSeats(saved, version.seats()));
    }

    // が1과 か1처럼 DB만 같은 번호로 보는 드문 경우. 어느 칸인지 알 수 없어 칸 목록 전체를 오류 위치로 알림
    private List<SeatJpaEntity> saveSeats(TemplateVersionJpaEntity version, List<Seat> seats) {
        List<SeatJpaEntity> entities = seats.stream()
                .map(seat -> SeatJpaEntity.builder()
                        .academyId(version.getAcademyId())
                        .templateVersion(version)
                        .seatNumber(seat.seatNumber())
                        .rowIdx(seat.row())
                        .colIdx(seat.col())
                        .build())
                .toList();
        try {
            return springDataSeatRepository.saveAllAndFlush(entities);
        } catch (DataIntegrityViolationException e) {
            ClassroomErrorCode errorCode = ClassroomErrorCode.DUPLICATE_SEAT_NUMBER;
            throw new InvalidLayoutException(errorCode, errorCode.getMessage(),
                    List.of(new InvalidField("layout.cells", errorCode.getMessage())));
        }
    }

    @Override
    public Optional<TemplateVersion> findById(Long academyId, Long templateVersionId) {
        return springDataTemplateVersionRepository.findByIdAndAcademyId(templateVersionId, academyId)
                .map(this::withSeats);
    }

    @Override
    public Optional<TemplateVersion> findLatest(Long academyId, Long seatTemplateId) {
        return springDataTemplateVersionRepository
                .findFirstByAcademyIdAndSeatTemplateIdOrderByVersionNoDesc(academyId, seatTemplateId)
                .map(this::withSeats);
    }

    private TemplateVersion withSeats(TemplateVersionJpaEntity version) {
        return toDomain(version, springDataSeatRepository
                .findByAcademyIdAndTemplateVersion_IdOrderByRowIdxAscColIdxAsc(
                        version.getAcademyId(), version.getId()));
    }

    private TemplateVersion toDomain(TemplateVersionJpaEntity version, List<SeatJpaEntity> seats) {
        return new TemplateVersion(
                version.getId(), version.getAcademyId(), version.getSeatTemplateId(), version.getVersionNo(),
                layoutJsonConverter.fromJson(version.getLayoutJson()),
                seats.stream().map(mapper::toDomain).toList());
    }
}
