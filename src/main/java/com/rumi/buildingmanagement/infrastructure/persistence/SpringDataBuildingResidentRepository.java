package com.rumi.buildingmanagement.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataBuildingResidentRepository
        extends JpaRepository<BuildingResidentJpaEntity, BuildingResidentJpaEntity.Key> {
}
