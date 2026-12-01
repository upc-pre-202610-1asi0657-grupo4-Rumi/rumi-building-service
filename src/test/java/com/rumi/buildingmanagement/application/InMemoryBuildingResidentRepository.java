package com.rumi.buildingmanagement.application;

import com.rumi.buildingmanagement.domain.model.BuildingResident;
import com.rumi.buildingmanagement.domain.repository.BuildingResidentRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class InMemoryBuildingResidentRepository implements BuildingResidentRepository {

    private final List<BuildingResident> residents = new ArrayList<>();

    @Override
    public Optional<BuildingResident> find(UUID buildingId, UUID userId) {
        return residents.stream()
                .filter(resident -> resident.buildingId().equals(buildingId) && resident.userId().equals(userId))
                .findFirst();
    }

    @Override
    public List<BuildingResident> findByBuildingId(UUID buildingId) {
        return residents.stream()
                .filter(resident -> resident.buildingId().equals(buildingId))
                .sorted(java.util.Comparator.comparing(BuildingResident::joinedAt)
                        .thenComparing(BuildingResident::userId))
                .toList();
    }

    @Override
    public BuildingResident save(BuildingResident resident) {
        if (find(resident.buildingId(), resident.userId()).isPresent()) {
            throw new IllegalStateException("Duplicate membership");
        }
        residents.add(resident);
        return resident;
    }

    List<BuildingResident> saved() {
        return List.copyOf(residents);
    }
}
