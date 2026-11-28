package com.rumi.buildingmanagement.infrastructure.messaging.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Deletes the events published longer ago than the retention. Failed events are kept for inspection.
 */
@Component
public class OutboxCleanup {

    private static final Logger LOGGER = LoggerFactory.getLogger(OutboxCleanup.class);

    private final SpringDataOutboxEventRepository repository;
    private final OutboxProperties.Cleanup settings;
    private final Clock clock;

    public OutboxCleanup(SpringDataOutboxEventRepository repository, OutboxProperties properties, Clock clock) {
        this.repository = repository;
        this.settings = properties.cleanup();
        this.clock = clock;
    }

    @Transactional
    public int deletePublishedEvents() {
        int deleted = repository.deletePublishedBefore(clock.instant().minus(settings.retention()));
        if (deleted > 0) {
            LOGGER.info("Deleted {} outbox events published more than {} ago", deleted, settings.retention());
        }
        return deleted;
    }
}
