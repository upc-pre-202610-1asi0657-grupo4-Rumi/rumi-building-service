package com.rumi.buildingmanagement.application;

import com.rumi.buildingmanagement.domain.event.InvitationCreated;
import com.rumi.buildingmanagement.domain.event.BuildingEventOutbox;
import com.rumi.buildingmanagement.domain.event.BuildingRegistered;
import com.rumi.buildingmanagement.domain.event.ResidentJoinedBuilding;

import java.util.ArrayList;
import java.util.List;

final class RecordingBuildingEventOutbox implements BuildingEventOutbox {

    final List<BuildingRegistered> buildingRegistered = new ArrayList<>();
    final List<ResidentJoinedBuilding> residentJoined = new ArrayList<>();
    final List<InvitationCreated> invitationCreated = new ArrayList<>();

    @Override
    public void add(BuildingRegistered event) {
        buildingRegistered.add(event);
    }

    @Override
    public void add(ResidentJoinedBuilding event) {
        residentJoined.add(event);
    }

    @Override
    public void add(InvitationCreated event) {
        invitationCreated.add(event);
    }
}
