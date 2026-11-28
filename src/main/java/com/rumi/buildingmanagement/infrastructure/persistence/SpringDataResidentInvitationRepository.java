package com.rumi.buildingmanagement.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataResidentInvitationRepository extends JpaRepository<ResidentInvitationJpaEntity, UUID> {

    List<ResidentInvitationJpaEntity> findByBuilding_IdOrderByCreatedAtDescIdAsc(UUID buildingId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ResidentInvitationJpaEntity> findByTokenHash(String tokenHash);
}
