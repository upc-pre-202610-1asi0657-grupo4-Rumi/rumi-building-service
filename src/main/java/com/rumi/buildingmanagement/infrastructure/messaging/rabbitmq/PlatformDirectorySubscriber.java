package com.rumi.buildingmanagement.infrastructure.messaging.rabbitmq;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rumi.buildingmanagement.application.PlatformDirectoryApplicationService;
import com.rumi.buildingmanagement.domain.model.BuildingSubscription;
import com.rumi.buildingmanagement.domain.model.UserDirectoryEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Keeps the projections of IAM users (UserProfileChanged) and Billing subscriptions (SubscriptionChanged). The body is
 * read here, not by a message converter, so the contract is only the JSON (unknown fields are ignored). A malformed
 * or incomplete message goes to the dead letter queue; the same event delivered twice is applied once.
 */
@Component
public class PlatformDirectorySubscriber {

    private static final Logger LOGGER = LoggerFactory.getLogger(PlatformDirectorySubscriber.class);

    private final PlatformDirectoryApplicationService directoryService;
    private final ObjectMapper objectMapper;

    public PlatformDirectorySubscriber(PlatformDirectoryApplicationService directoryService,
                                       ObjectMapper objectMapper) {
        this.directoryService = directoryService;
        this.objectMapper = objectMapper.copy().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    @RabbitListener(queues = PlatformDirectoryMessagingConfiguration.USER_PROFILE_CHANGED_QUEUE)
    public void onUserProfileChanged(Message message) {
        UserProfileChangedMessage event = read(message, UserProfileChangedMessage.class, "UserProfileChanged");
        if (event.userId() == null || event.fullName() == null || event.status() == null) {
            throw new AmqpRejectAndDontRequeueException("UserProfileChanged message is missing fields");
        }
        apply("UserProfileChanged", event.eventId(), () -> directoryService.applyUserProfileChanged(event.eventId(),
                new UserDirectoryEntry(event.userId(), event.fullName(), event.status(), event.occurredAt())));
    }

    @RabbitListener(queues = PlatformDirectoryMessagingConfiguration.SUBSCRIPTION_CHANGED_QUEUE)
    public void onSubscriptionChanged(Message message) {
        SubscriptionChangedMessage event = read(message, SubscriptionChangedMessage.class, "SubscriptionChanged");
        if (event.buildingId() == null || event.subscriptionId() == null || event.planCode() == null
                || event.status() == null) {
            throw new AmqpRejectAndDontRequeueException("SubscriptionChanged message is missing fields");
        }
        apply("SubscriptionChanged", event.eventId(), () -> directoryService.applySubscriptionChanged(event.eventId(),
                new BuildingSubscription(event.buildingId(), event.subscriptionId(), event.planCode(), event.status(),
                        event.startsAt(), event.expiresAt(), event.occurredAt())));
    }

    private void apply(String type, UUID eventId, BooleanSupplier application) {
        try {
            if (!application.getAsBoolean()) {
                LOGGER.info("{} {} was already applied; discarded", type, eventId);
            }
        } catch (DataIntegrityViolationException concurrentDuplicate) {
            LOGGER.info("{} {} was applied by a concurrent delivery; discarded", type, eventId);
        }
    }

    private <T extends WithEnvelope> T read(Message message, Class<T> type, String eventType) {
        try {
            T event = objectMapper.readValue(message.getBody(), type);
            if (event == null || event.eventId() == null || event.occurredAt() == null) {
                throw new AmqpRejectAndDontRequeueException(eventType + " message is missing fields");
            }
            return event;
        } catch (IOException malformed) {
            throw new AmqpRejectAndDontRequeueException(eventType + " message is not valid JSON", malformed);
        }
    }

    interface WithEnvelope {
        UUID eventId();

        Instant occurredAt();
    }

    /** JSON of rumi-iam-service on rumi.iam.events, routing key iam.user-profile.changed. */
    record UserProfileChangedMessage(UUID eventId, UUID userId, String fullName, String status, Instant occurredAt)
            implements WithEnvelope {
    }

    /** JSON of rumi-billing-service on rumi.billing.events, routing key billing.subscription.changed. */
    record SubscriptionChangedMessage(UUID eventId, UUID subscriptionId, UUID buildingId, String planCode,
                                      String status, Instant startsAt, Instant expiresAt, Instant occurredAt)
            implements WithEnvelope {
    }
}
