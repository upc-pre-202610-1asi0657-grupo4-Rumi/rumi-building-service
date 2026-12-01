package com.rumi.buildingmanagement.domain.event;

/**
 * Transactional outbox of the building events. {@link #add} must run in the same transaction that changes the
 * building: either both are stored or neither is. A relay publishes the stored events afterwards.
 */
public interface BuildingEventOutbox {

    void add(BuildingRegistered event);

    void add(ResidentJoinedBuilding event);

    void add(InvitationCreated event);
}
