package com.rumi.buildingmanagement.infrastructure.persistence;

import com.rumi.buildingmanagement.domain.model.ResidentInvitation;
import com.rumi.buildingmanagement.domain.repository.ResidentInvitationRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaResidentInvitationRepository implements ResidentInvitationRepository {

    private final SpringDataResidentInvitationRepository springDataRepository;
    private final SpringDataBuildingRepository springDataBuildingRepository;

    public JpaResidentInvitationRepository(
            SpringDataResidentInvitationRepository springDataRepository,
            SpringDataBuildingRepository springDataBuildingRepository
    ) {
        this.springDataRepository = springDataRepository;
        this.springDataBuildingRepository = springDataBuildingRepository;
    }

    @Override
    public List<ResidentInvitation> findByBuildingId(UUID buildingId) {
        return springDataRepository.findByBuilding_IdOrderByCreatedAtDescIdAsc(buildingId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<ResidentInvitation> findByTokenHashForUpdate(String tokenHash) {
        return springDataRepository.findByTokenHash(tokenHash).map(this::toDomain);
    }

    @Override
    public ResidentInvitation save(ResidentInvitation invitation) {
        return toDomain(springDataRepository.save(toEntity(invitation)));
    }

    private ResidentInvitationJpaEntity toEntity(ResidentInvitation invitation) {
        return new ResidentInvitationJpaEntity(
                invitation.getId(),
                springDataBuildingRepository.getReferenceById(invitation.getBuildingId()),
                invitation.getOccupancy(),
                invitation.getTokenHash(),
                invitation.getInvitedBy(),
                invitation.getStatus(),
                invitation.getCreatedAt(),
                invitation.getExpiresAt(),
                invitation.getUsedAt(),
                invitation.getUsedBy()
        );
    }

    private ResidentInvitation toDomain(ResidentInvitationJpaEntity entity) {
        return new ResidentInvitation(
                entity.getId(),
                entity.getBuilding().getId(),
                entity.getOccupancy(),
                entity.getTokenHash(),
                entity.getInvitedBy(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getExpiresAt(),
                entity.getUsedAt(),
                entity.getUsedBy()
        );
    }
}
