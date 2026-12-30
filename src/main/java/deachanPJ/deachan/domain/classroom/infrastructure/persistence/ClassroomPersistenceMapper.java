package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import deachanPJ.deachan.domain.classroom.domain.model.Classroom;
import deachanPJ.deachan.domain.classroom.domain.model.Seat;
import deachanPJ.deachan.domain.classroom.domain.model.SeatTemplate;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ClassroomPersistenceMapper {

    Classroom toDomain(ClassroomJpaEntity entity);

    // Lombok getter가 isDefault()라 MapStruct가 이름을 default로 읽으므로 직접 작성
    default SeatTemplate toDomain(SeatTemplateJpaEntity entity) {
        return new SeatTemplate(
                entity.getId(), entity.getAcademyId(), entity.getClassroomId(), entity.getName(),
                entity.isDefault(), entity.getLockVersion(), entity.getUpdatedAt());
    }

    default Seat toDomain(SeatJpaEntity entity) {
        return new Seat(entity.getId(), entity.getSeatNumber(), entity.getRowIdx(), entity.getColIdx());
    }
}
