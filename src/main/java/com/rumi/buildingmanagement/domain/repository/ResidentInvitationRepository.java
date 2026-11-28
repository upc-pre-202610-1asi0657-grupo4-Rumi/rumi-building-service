package com.rumi.buildingmanagement.domain.repository;

import com.rumi.buildingmanagement.domain.model.ResidentInvitation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResidentInvitationRepository {

    List<ResidentInvitation> findByBuildingId(UUID buildingId);

    /**
     * Finds the invitation of a token hash and locks it until the transaction ends, so two acceptances of the
     * same token run one after the other.
     */
    Optional<ResidentInvitation> findByTokenHashForUpdate(String tokenHash);

    ResidentInvitation save(ResidentInvitation invitation);
}
