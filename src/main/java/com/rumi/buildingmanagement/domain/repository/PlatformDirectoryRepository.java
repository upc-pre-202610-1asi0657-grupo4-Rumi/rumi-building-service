package com.rumi.buildingmanagement.domain.repository;

import com.rumi.buildingmanagement.domain.model.BuildingSubscription;
import com.rumi.buildingmanagement.domain.model.UserDirectoryEntry;

import java.util.Optional;
import java.util.UUID;

/**
 * The local projections of other services that the platform lists of Building need (T10b): the users of IAM and the
 * subscriptions of Billing.
 */
public interface PlatformDirectoryRepository {

    Optional<UserDirectoryEntry> findUser(UUID userId);

    void saveUser(UserDirectoryEntry entry);

    Optional<BuildingSubscription> findSubscription(UUID buildingId);

    void saveSubscription(BuildingSubscription subscription);
}
