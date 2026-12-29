package deachanPJ.deachan.domain.academy.infrastructure.persistence;

import deachanPJ.deachan.domain.academy.domain.model.Academy;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AcademyPersistenceMapper {

    Academy toDomain(AcademyJpaEntity entity);
}
