package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.domain.user.domain.model.AdminInvitation;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AdminInvitationPersistenceMapper {

    AdminInvitationJpaEntity toEntity(AdminInvitation invitation);

    default AdminInvitation toDomain(AdminInvitationJpaEntity entity) {
        return AdminInvitation.reconstruct(
                entity.getId(), entity.getAcademyId(), entity.getName(), entity.getUsername(),
                entity.getEmail(), entity.getTokenHash(), entity.getExpiresAt(), entity.getUsedAt());
    }
}
