package com.rumi.buildingmanagement.domain.repository;

import com.rumi.buildingmanagement.domain.model.BuildingResident;

import java.util.Optional;
import java.util.UUID;

public interface BuildingResidentRepository {

    Optional<BuildingResident> find(UUID buildingId, UUID userId);

    BuildingResident save(BuildingResident resident);
}
