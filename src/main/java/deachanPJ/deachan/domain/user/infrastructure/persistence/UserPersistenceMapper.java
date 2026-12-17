package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.domain.user.domain.model.User;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserPersistenceMapper {

    UserJpaEntity toEntity(User user);

    default User toDomain(UserJpaEntity entity) {
        return User.reconstruct(
                entity.getId(), entity.getAcademyId(), entity.getRole(), entity.getStatus(),
                entity.getSuspendedReason(), entity.getLoginId(), entity.getPasswordHash(),
                entity.getName(), entity.getEmail());
    }
}
