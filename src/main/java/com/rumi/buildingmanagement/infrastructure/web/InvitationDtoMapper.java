package com.rumi.buildingmanagement.infrastructure.web;

import com.rumi.buildingmanagement.application.IssuedInvitation;
import com.rumi.buildingmanagement.domain.model.BuildingResident;
import com.rumi.buildingmanagement.domain.model.ResidentInvitation;
import com.rumi.buildingmanagement.infrastructure.config.InvitationProperties;
import com.rumi.buildingmanagement.infrastructure.web.dto.BuildingResidentResponseDto;
import com.rumi.buildingmanagement.infrastructure.web.dto.CreatedInvitationResponseDto;
import com.rumi.buildingmanagement.infrastructure.web.dto.InvitationResponseDto;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Component
public class InvitationDtoMapper {

    private final InvitationProperties properties;
    private final Clock clock;

    public InvitationDtoMapper(InvitationProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public InvitationResponseDto toResponse(ResidentInvitation invitation) {
        return new InvitationResponseDto(
                invitation.getId(),
                invitation.getBuildingId(),
                invitation.getOccupancy(),
                invitation.statusAt(clock.instant()),
                invitation.getCreatedAt(),
                invitation.getExpiresAt(),
                invitation.getUsedAt()
        );
    }

    public BuildingResidentResponseDto toResponse(BuildingResident resident) {
        return new BuildingResidentResponseDto(resident.buildingId(), resident.occupancy(), resident.joinedAt());
    }

    public CreatedInvitationResponseDto toCreatedResponse(IssuedInvitation issued) {
        ResidentInvitation invitation = issued.invitation();
        return new CreatedInvitationResponseDto(
                invitation.getId(),
                invitation.getBuildingId(),
                invitation.getOccupancy(),
                invitation.statusAt(clock.instant()),
                invitation.getCreatedAt(),
                invitation.getExpiresAt(),
                issued.token(),
                properties.invitationUrl(issued.token())
        );
    }
}
