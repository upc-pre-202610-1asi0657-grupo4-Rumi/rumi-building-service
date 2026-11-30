package com.rumi.buildingmanagement.infrastructure.messaging.rabbitmq;

import com.rumi.buildingmanagement.domain.event.InvitationCreated;
import com.rumi.buildingmanagement.domain.event.BuildingRegistered;
import com.rumi.buildingmanagement.domain.event.ResidentJoinedBuilding;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exchange of the Building Management events. Building does not declare queues on it: each consumer declares and
 * binds its own (for example, rumi.iam.building-registered).
 */
@Configuration
public class BuildingMessagingConfiguration {

    public static final String EXCHANGE = "rumi.building-management.events";
    public static final String BUILDING_REGISTERED_ROUTING_KEY = "building-management.building.registered";
    public static final String RESIDENT_JOINED_ROUTING_KEY = "building-management.resident.joined";
    public static final String INVITATION_CREATED_ROUTING_KEY = "building-management.invitation.created";

    @Bean
    public TopicExchange buildingManagementEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    static String routingKeyFor(String eventType) {
        if (BuildingRegistered.EVENT_TYPE.equals(eventType)) {
            return BUILDING_REGISTERED_ROUTING_KEY;
        }
        if (ResidentJoinedBuilding.EVENT_TYPE.equals(eventType)) {
            return RESIDENT_JOINED_ROUTING_KEY;
        }
        if (InvitationCreated.EVENT_TYPE.equals(eventType)) {
            return INVITATION_CREATED_ROUTING_KEY;
        }
        throw new IllegalArgumentException("No routing key for event type " + eventType);
    }

    /**
     * The outbox relay publishes on its own connection: while the broker is down, the listeners retrying to connect
     * never hold it up, so a failed attempt is recorded and backed off at once (and a publisher never blocks the
     * consumers).
     */
    @Bean
    public RabbitTemplateCustomizer publisherConnection() {
        return template -> template.setUsePublisherConnection(true);
    }
}
