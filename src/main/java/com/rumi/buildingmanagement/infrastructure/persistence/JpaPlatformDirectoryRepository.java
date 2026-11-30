package com.rumi.buildingmanagement.infrastructure.persistence;

import com.rumi.buildingmanagement.domain.model.BuildingSubscription;
import com.rumi.buildingmanagement.domain.model.UserDirectoryEntry;
import com.rumi.buildingmanagement.domain.repository.PlatformDirectoryRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaPlatformDirectoryRepository implements PlatformDirectoryRepository {

    private final SpringDataUserDirectoryRepository users;
    private final SpringDataBuildingSubscriptionRepository subscriptions;

    public JpaPlatformDirectoryRepository(SpringDataUserDirectoryRepository users,
                                          SpringDataBuildingSubscriptionRepository subscriptions) {
        this.users = users;
        this.subscriptions = subscriptions;
    }

    @Override
    public Optional<UserDirectoryEntry> findUser(UUID userId) {
        return users.findById(userId).map(UserDirectoryJpaEntity::toDomain);
    }

    @Override
    public void saveUser(UserDirectoryEntry entry) {
        users.save(new UserDirectoryJpaEntity(entry));
    }

    @Override
    public Optional<BuildingSubscription> findSubscription(UUID buildingId) {
        return subscriptions.findById(buildingId).map(BuildingSubscriptionJpaEntity::toDomain);
    }

    @Override
    public void saveSubscription(BuildingSubscription subscription) {
        subscriptions.save(new BuildingSubscriptionJpaEntity(subscription));
    }
}
