package com.rumi.buildingmanagement.domain.repository;

import com.rumi.buildingmanagement.domain.model.BuildingResident;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface BuildingResidentRepository {

    Optional<BuildingResident> find(UUID buildingId, UUID userId);

    /** Members of the building, oldest join first with a stable user-id tie breaker. */
    List<BuildingResident> findByBuildingId(UUID buildingId);

    BuildingResident save(BuildingResident resident);
}
