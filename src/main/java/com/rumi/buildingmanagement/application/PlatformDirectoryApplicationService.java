package com.rumi.buildingmanagement.application;

import com.rumi.buildingmanagement.domain.model.BuildingSubscription;
import com.rumi.buildingmanagement.domain.model.UserDirectoryEntry;
import com.rumi.buildingmanagement.domain.repository.PlatformDirectoryRepository;
import com.rumi.buildingmanagement.domain.repository.ProcessedEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Keeps the local projections of IAM users and Billing subscriptions (T10b). Idempotent by eventId, and an event older
 * than what is stored is discarded (events of different publishers may arrive out of order).
 */
@Service
public class PlatformDirectoryApplicationService {

    static final String USER_PROFILE_CHANGED = "UserProfileChanged";
    static final String SUBSCRIPTION_CHANGED = "SubscriptionChanged";

    private final PlatformDirectoryRepository directory;
    private final ProcessedEventRepository processedEvents;
    private final Clock clock;

    public PlatformDirectoryApplicationService(PlatformDirectoryRepository directory,
                                               ProcessedEventRepository processedEvents, Clock clock) {
        this.directory = directory;
        this.processedEvents = processedEvents;
        this.clock = clock;
    }

    /**
     * @return false if the event had already been applied
     */
    @Transactional
    public boolean applyUserProfileChanged(UUID eventId, UserDirectoryEntry entry) {
        if (processedEvents.isProcessed(eventId)) {
            return false;
        }
        boolean newer = directory.findUser(entry.userId())
                .map(stored -> !stored.updatedAt().isAfter(entry.updatedAt()))
                .orElse(true);
        if (newer) {
            directory.saveUser(entry);
        }
        processedEvents.markProcessed(eventId, USER_PROFILE_CHANGED, now());
        return true;
    }

    /**
     * Keeps the latest subscription of the building: a new subscription replaces the previous one.
     *
     * @return false if the event had already been applied
     */
    @Transactional
    public boolean applySubscriptionChanged(UUID eventId, BuildingSubscription subscription) {
        if (processedEvents.isProcessed(eventId)) {
            return false;
        }
        boolean newer = directory.findSubscription(subscription.buildingId())
                .map(stored -> !stored.updatedAt().isAfter(subscription.updatedAt()))
                .orElse(true);
        if (newer) {
            directory.saveSubscription(subscription);
        }
        processedEvents.markProcessed(eventId, SUBSCRIPTION_CHANGED, now());
        return true;
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
