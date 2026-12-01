package com.rumi.buildingmanagement.infrastructure.persistence;

import com.rumi.buildingmanagement.domain.model.BuildingResident;
import com.rumi.buildingmanagement.domain.repository.BuildingResidentRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

@Repository
public class JpaBuildingResidentRepository implements BuildingResidentRepository {

    private final SpringDataBuildingResidentRepository springDataRepository;

    public JpaBuildingResidentRepository(SpringDataBuildingResidentRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public Optional<BuildingResident> find(UUID buildingId, UUID userId) {
        return springDataRepository.findById(new BuildingResidentJpaEntity.Key(buildingId, userId)).map(this::toDomain);
    }

    @Override
    public List<BuildingResident> findByBuildingId(UUID buildingId) {
        return springDataRepository.findByBuildingIdOrderByJoinedAtAscUserIdAsc(buildingId).stream()
                .map(this::toDomain).toList();
    }

    /** Flushes at once, so that a duplicate membership fails here, on the primary key. */
    @Override
    public BuildingResident save(BuildingResident resident) {
        return toDomain(springDataRepository.saveAndFlush(new BuildingResidentJpaEntity(
                resident.buildingId(), resident.userId(), resident.occupancy(), resident.invitationId(),
                resident.joinedAt())));
    }

    private BuildingResident toDomain(BuildingResidentJpaEntity entity) {
        return new BuildingResident(entity.getBuildingId(), entity.getUserId(), entity.getOccupancy(),
                entity.getInvitationId(), entity.getJoinedAt());
    }
}
