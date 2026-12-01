package com.rumi.buildingmanagement.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataBuildingResidentRepository
        extends JpaRepository<BuildingResidentJpaEntity, BuildingResidentJpaEntity.Key> {

    List<BuildingResidentJpaEntity> findByBuildingIdOrderByJoinedAtAscUserIdAsc(UUID buildingId);
}
