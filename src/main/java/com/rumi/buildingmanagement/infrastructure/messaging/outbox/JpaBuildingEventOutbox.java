package com.rumi.buildingmanagement.infrastructure.messaging.outbox;

import com.rumi.buildingmanagement.domain.event.InvitationCreated;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rumi.buildingmanagement.domain.event.BuildingEventOutbox;
import com.rumi.buildingmanagement.domain.event.BuildingRegistered;
import com.rumi.buildingmanagement.domain.event.ResidentJoinedBuilding;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores the events as JSON in outbox_events. MANDATORY: it refuses to run outside the transaction that changes
 * the building, which is what makes the outbox atomic.
 */
@Component
public class JpaBuildingEventOutbox implements BuildingEventOutbox {

    private final SpringDataOutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public JpaBuildingEventOutbox(SpringDataOutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(BuildingRegistered event) {
        repository.save(new OutboxEventJpaEntity(
                event.eventId(), event.buildingId(), BuildingRegistered.EVENT_TYPE, toJson(event), event.occurredAt()));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(ResidentJoinedBuilding event) {
        repository.save(new OutboxEventJpaEntity(
                event.eventId(), event.buildingId(), ResidentJoinedBuilding.EVENT_TYPE, toJson(event),
                event.occurredAt()));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(InvitationCreated event) {
        repository.save(new OutboxEventJpaEntity(
                event.eventId(), event.buildingId(), InvitationCreated.EVENT_TYPE, toJson(event), event.occurredAt()));
    }

    private String toJson(Object event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cannot serialize event " + event.getClass().getSimpleName(), exception);
        }
    }
}
