package com.rumi.buildingmanagement.application;

import com.rumi.buildingmanagement.BuildingFixtures;
import com.rumi.buildingmanagement.MutableClock;
import com.rumi.buildingmanagement.domain.event.BuildingRegistered;
import com.rumi.buildingmanagement.domain.event.ResidentJoinedBuilding;
import com.rumi.buildingmanagement.domain.model.Building;
import com.rumi.buildingmanagement.domain.model.BuildingResident;
import com.rumi.buildingmanagement.domain.model.BuildingStatus;
import com.rumi.buildingmanagement.domain.model.InvitationAlreadyUsedException;
import com.rumi.buildingmanagement.domain.model.InvitationExpiredException;
import com.rumi.buildingmanagement.domain.model.InvitationStatus;
import com.rumi.buildingmanagement.domain.model.OccupancyType;
import com.rumi.buildingmanagement.domain.model.ResidentInvitation;
import com.rumi.buildingmanagement.domain.model.Sensor;
import com.rumi.buildingmanagement.domain.model.SensorStatus;
import com.rumi.buildingmanagement.domain.model.SensorType;
import com.rumi.buildingmanagement.domain.repository.BuildingRepository;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BuildingApplicationServiceTest {

    private final BuildingRepository repository = new InMemoryBuildingRepository();
    private final InMemorySensorRepository sensorRepository = new InMemorySensorRepository();
    private final InMemoryResidentInvitationRepository invitationRepository =
            new InMemoryResidentInvitationRepository();
    private static final Instant NOW = Instant.parse("2026-11-28T06:00:00Z");

    private final FakeInvitationTokenGenerator tokens = new FakeInvitationTokenGenerator();
    private final RecordingBuildingEventOutbox outbox = new RecordingBuildingEventOutbox();
    private final InMemoryBuildingResidentRepository residentRepository = new InMemoryBuildingResidentRepository();
    private final MutableClock clock = new MutableClock(NOW);
    private final BuildingApplicationService service = new BuildingApplicationService(
            repository, sensorRepository, invitationRepository, residentRepository, tokens,
            new InvitationPolicy(Duration.ofDays(7)), outbox, clock);

    @Test
    void registeringABuildingAddsBuildingRegisteredToTheOutbox() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThat(outbox.buildingRegistered).singleElement().satisfies(event -> {
            assertThat(event.eventId()).isNotNull();
            assertThat(event.buildingId()).isEqualTo(building.getId());
            assertThat(event.administratorId()).isEqualTo(BuildingFixtures.ADMINISTRATOR_ID);
            assertThat(event.name()).isEqualTo("Torre Miraflores");
            assertThat(event.occurredAt()).isEqualTo(NOW);
        });
    }

    @Test
    void theStoredInstantsHaveNoFractionOfASecond() {
        clock.set(Instant.parse("2026-11-28T06:00:00.122094500Z"));

        service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThat(outbox.buildingRegistered).singleElement()
                .satisfies(event -> assertThat(event.occurredAt()).isEqualTo(NOW));
    }

    @Test
    void eachRegistrationGetsItsOwnEventId() {
        service.registerBuilding(BuildingFixtures.pendingBuilding());
        service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThat(outbox.buildingRegistered).extracting(BuildingRegistered::eventId).doesNotHaveDuplicates()
                .hasSize(2);
    }

    @Test
    void registersAndFindsABuildingThroughTheDomainRepository() {
        Building building = BuildingFixtures.pendingBuilding();

        service.registerBuilding(building);

        assertThat(service.findBuildingById(building.getId())).containsSame(building);
    }

    @Test
    void listsEveryRegisteredBuilding() {
        Building first = service.registerBuilding(BuildingFixtures.pendingBuilding());
        Building second = service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThat(service.listBuildings(null)).containsExactly(first, second);
    }

    @Test
    void listsOnlyTheBuildingsOfAnAdministrator() {
        UUID otherAdministrator = UUID.randomUUID();
        service.registerBuilding(BuildingFixtures.pendingBuilding());
        Building owned = service.registerBuilding(
                Building.register(UUID.randomUUID(), BuildingFixtures.profile(), otherAdministrator));

        assertThat(service.listBuildings(otherAdministrator)).containsExactly(owned);
    }

    @Test
    void getsARegisteredBuilding() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThat(service.getBuilding(building.getId())).isSameAs(building);
    }

    @Test
    void failsToGetAnUnknownBuilding() {
        UUID unknownId = UUID.randomUUID();

        assertThatThrownBy(() -> service.getBuilding(unknownId))
                .isInstanceOf(BuildingNotFoundException.class)
                .hasMessage("Building " + unknownId + " was not found");
    }

    @Test
    void registersAPendingSensorInABuilding() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());

        Sensor sensor = service.registerSensor(building.getId(), "FLOOR-3-NORTH", SensorType.ACCELEROMETER);

        assertThat(sensor.getId()).isNotNull();
        assertThat(sensor.getBuildingId()).isEqualTo(building.getId());
        assertThat(sensor.getZone()).isEqualTo("FLOOR-3-NORTH");
        assertThat(sensor.getType()).isEqualTo(SensorType.ACCELEROMETER);
        assertThat(sensor.getStatus()).isEqualTo(SensorStatus.PENDING);
        assertThat(sensorRepository.saved()).containsExactly(sensor);
    }

    @Test
    void failsToRegisterASensorInAnUnknownBuilding() {
        assertThatThrownBy(() -> service.registerSensor(UUID.randomUUID(), "FLOOR-3-NORTH", SensorType.ACCELEROMETER))
                .isInstanceOf(BuildingNotFoundException.class);
        assertThat(sensorRepository.saved()).isEmpty();
    }

    @Test
    void listsOnlyTheSensorsOfTheRequestedBuilding() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        Building other = service.registerBuilding(BuildingFixtures.pendingBuilding());
        Sensor sensor = service.registerSensor(building.getId(), "FLOOR-3-NORTH", SensorType.ACCELEROMETER);
        service.registerSensor(other.getId(), "ROOF-SOUTH", SensorType.INCLINOMETER);

        assertThat(service.listSensors(building.getId())).containsExactly(sensor);
    }

    @Test
    void failsToListTheSensorsOfAnUnknownBuilding() {
        assertThatThrownBy(() -> service.listSensors(UUID.randomUUID()))
                .isInstanceOf(BuildingNotFoundException.class);
    }

    @Test
    void activatingTheFirstSensorActivatesItsBuilding() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        Sensor sensor = service.registerSensor(building.getId(), "FLOOR-3-NORTH", SensorType.ACCELEROMETER);

        Sensor updated = service.updateSensorStatus(sensor.getId(), SensorStatus.ACTIVE);

        assertThat(updated.getStatus()).isEqualTo(SensorStatus.ACTIVE);
        assertThat(service.getBuilding(building.getId()).getStatus()).isEqualTo(BuildingStatus.ACTIVE);
    }

    @Test
    void aSensorThatDoesNotBecomeActiveLeavesTheBuildingPending() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        Sensor sensor = service.registerSensor(building.getId(), "FLOOR-3-NORTH", SensorType.ACCELEROMETER);

        Sensor updated = service.updateSensorStatus(sensor.getId(), SensorStatus.INACTIVE);

        assertThat(updated.getStatus()).isEqualTo(SensorStatus.INACTIVE);
        assertThat(service.getBuilding(building.getId()).getStatus()).isEqualTo(BuildingStatus.PENDING_SENSORS);
    }

    @Test
    void anActiveBuildingStaysActiveWhenItsSensorIsDeactivated() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        Sensor sensor = service.registerSensor(building.getId(), "FLOOR-3-NORTH", SensorType.ACCELEROMETER);
        service.updateSensorStatus(sensor.getId(), SensorStatus.ACTIVE);

        service.updateSensorStatus(sensor.getId(), SensorStatus.INACTIVE);

        assertThat(service.getBuilding(building.getId()).getStatus()).isEqualTo(BuildingStatus.ACTIVE);
    }

    @Test
    void failsToUpdateTheStatusOfAnUnknownSensor() {
        UUID unknownId = UUID.randomUUID();

        assertThatThrownBy(() -> service.updateSensorStatus(unknownId, SensorStatus.ACTIVE))
                .isInstanceOf(SensorNotFoundException.class)
                .hasMessage("Sensor " + unknownId + " was not found");
    }

    // --- Invitations

    private static final UUID STRANGER_ID = UUID.fromString("0e5a7c9b-1d3f-4b6a-8c2e-4f6a8b0c2d4e");

    @Test
    void theAdministratorInvitesAResidentAndGetsTheTokenOnce() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());

        IssuedInvitation issued = service.inviteResident(BuildingFixtures.ADMINISTRATOR_ID, building.getId(),
                OccupancyType.OWNER);

        ResidentInvitation invitation = issued.invitation();
        assertThat(issued.token()).isEqualTo("token-1");
        assertThat(invitation.getTokenHash()).isEqualTo(tokens.hash("token-1")).isNotEqualTo(issued.token());
        assertThat(invitation.getBuildingId()).isEqualTo(building.getId());
        assertThat(invitation.getOccupancy()).isEqualTo(OccupancyType.OWNER);
        assertThat(invitation.getInvitedBy()).isEqualTo(BuildingFixtures.ADMINISTRATOR_ID);
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(invitation.getCreatedAt()).isEqualTo(NOW);
        assertThat(invitation.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(invitationRepository.saved()).containsExactly(invitation);
        assertThat(issued.toString()).doesNotContain(issued.token());
        assertThat(outbox.invitationCreated).singleElement().satisfies(event -> {
            assertThat(event.invitationId()).isEqualTo(invitation.getId());
            assertThat(event.buildingId()).isEqualTo(building.getId());
            assertThat(event.invitedBy()).isEqualTo(BuildingFixtures.ADMINISTRATOR_ID);
            assertThat(event.occupancy()).isEqualTo("OWNER");
            assertThat(event.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
            assertThat(event.occurredAt()).isEqualTo(NOW);
            assertThat(event.toString()).doesNotContain(issued.token()).doesNotContain(invitation.getTokenHash());
        });
    }

    @Test
    void theAdministratorOfAnotherBuildingCannotInvite() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThatThrownBy(() -> service.inviteResident(STRANGER_ID, building.getId(), OccupancyType.TENANT))
                .isInstanceOf(NotBuildingAdministratorException.class)
                .hasMessage("Only the administrator of building " + building.getId() + " can manage its invitations");
        assertThat(invitationRepository.saved()).isEmpty();
        assertThat(outbox.invitationCreated).isEmpty();
    }

    @Test
    void failsToInviteAResidentToAnUnknownBuilding() {
        assertThatThrownBy(() -> service.inviteResident(BuildingFixtures.ADMINISTRATOR_ID, UUID.randomUUID(),
                OccupancyType.OWNER))
                .isInstanceOf(BuildingNotFoundException.class);
        assertThat(invitationRepository.saved()).isEmpty();
    }

    @Test
    void listsOnlyTheInvitationsOfTheRequestedBuildingToItsAdministrator() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        Building other = service.registerBuilding(BuildingFixtures.pendingBuilding());
        ResidentInvitation invitation = service.inviteResident(
                BuildingFixtures.ADMINISTRATOR_ID, building.getId(), OccupancyType.OWNER).invitation();
        service.inviteResident(BuildingFixtures.ADMINISTRATOR_ID, other.getId(), OccupancyType.TENANT);

        assertThat(service.listInvitations(BuildingFixtures.ADMINISTRATOR_ID, building.getId()))
                .containsExactly(invitation);
    }

    @Test
    void theAdministratorOfAnotherBuildingCannotListItsInvitations() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThatThrownBy(() -> service.listInvitations(STRANGER_ID, building.getId()))
                .isInstanceOf(NotBuildingAdministratorException.class);
    }

    @Test
    void failsToListTheInvitationsOfAnUnknownBuilding() {
        assertThatThrownBy(() -> service.listInvitations(BuildingFixtures.ADMINISTRATOR_ID, UUID.randomUUID()))
                .isInstanceOf(BuildingNotFoundException.class);
    }

    @Test
    void listsResidentsOnlyForTheBuildingAdministrator() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        Building other = service.registerBuilding(BuildingFixtures.pendingBuilding());
        service.acceptInvitation(RESIDENT_ID,
                service.inviteResident(BuildingFixtures.ADMINISTRATOR_ID, building.getId(), OccupancyType.TENANT)
                        .token());
        service.acceptInvitation(UUID.randomUUID(),
                service.inviteResident(BuildingFixtures.ADMINISTRATOR_ID, other.getId(), OccupancyType.OWNER)
                        .token());

        assertThat(service.listResidents(BuildingFixtures.ADMINISTRATOR_ID, building.getId()))
                .extracting(BuildingResident::userId).containsExactly(RESIDENT_ID);
    }

    @Test
    void anotherAdministratorCannotListBuildingResidents() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThatThrownBy(() -> service.listResidents(STRANGER_ID, building.getId()))
                .isInstanceOf(NotBuildingAdministratorException.class);
    }

    @Test
    void cannotListResidentsOfAnUnknownBuilding() {
        assertThatThrownBy(() -> service.listResidents(BuildingFixtures.ADMINISTRATOR_ID, UUID.randomUUID()))
                .isInstanceOf(BuildingNotFoundException.class);
    }

    // --- Accepting an invitation

    private static final UUID RESIDENT_ID = UUID.fromString("d4e5f6a7-b8c9-4d0e-9f1a-2b3c4d5e6f70");

    private IssuedInvitation invitedTenant(Building building) {
        return service.inviteResident(BuildingFixtures.ADMINISTRATOR_ID, building.getId(), OccupancyType.TENANT);
    }

    @Test
    void aResidentAcceptsAnInvitationAndResidentJoinedBuildingGoesToTheOutbox() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        IssuedInvitation issued = invitedTenant(building);
        clock.advance(Duration.ofHours(2));

        BuildingResident resident = service.acceptInvitation(RESIDENT_ID, issued.token());

        assertThat(resident).isEqualTo(new BuildingResident(building.getId(), RESIDENT_ID, OccupancyType.TENANT,
                issued.invitation().getId(), NOW.plus(Duration.ofHours(2))));
        assertThat(residentRepository.saved()).containsExactly(resident);
        assertThat(invitationRepository.saved()).singleElement().satisfies(invitation -> {
            assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.USED);
            assertThat(invitation.getUsedBy()).isEqualTo(RESIDENT_ID);
        });
        assertThat(outbox.residentJoined).singleElement().satisfies(event -> {
            assertThat(event.eventId()).isNotNull();
            assertThat(event.buildingId()).isEqualTo(building.getId());
            assertThat(event.residentId()).isEqualTo(RESIDENT_ID);
            assertThat(event.invitationId()).isEqualTo(issued.invitation().getId());
            assertThat(event.occupancy()).isEqualTo(OccupancyType.TENANT);
            assertThat(event.occurredAt()).isEqualTo(NOW.plus(Duration.ofHours(2)));
        });
    }

    @Test
    void acceptingTwiceWithTheSameTokenReturnsTheSameMembershipAndPublishesOnce() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        IssuedInvitation issued = invitedTenant(building);
        BuildingResident first = service.acceptInvitation(RESIDENT_ID, issued.token());

        BuildingResident second = service.acceptInvitation(RESIDENT_ID, issued.token());

        assertThat(second).isEqualTo(first);
        assertThat(outbox.residentJoined).extracting(ResidentJoinedBuilding::residentId).containsExactly(RESIDENT_ID);
    }

    @Test
    void anotherResidentCannotUseAnAcceptedInvitation() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        IssuedInvitation issued = invitedTenant(building);
        service.acceptInvitation(RESIDENT_ID, issued.token());

        assertThatThrownBy(() -> service.acceptInvitation(UUID.randomUUID(), issued.token()))
                .isInstanceOf(InvitationAlreadyUsedException.class);
        assertThat(residentRepository.saved()).hasSize(1);
        assertThat(outbox.residentJoined).hasSize(1);
    }

    @Test
    void anExpiredInvitationCannotBeAccepted() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        IssuedInvitation issued = invitedTenant(building);
        clock.advance(Duration.ofDays(7));

        assertThatThrownBy(() -> service.acceptInvitation(RESIDENT_ID, issued.token()))
                .isInstanceOf(InvitationExpiredException.class);
        assertThat(residentRepository.saved()).isEmpty();
        assertThat(outbox.residentJoined).isEmpty();
    }

    @Test
    void anUnknownTokenIsNotFound() {
        assertThatThrownBy(() -> service.acceptInvitation(RESIDENT_ID, "not-a-token"))
                .isInstanceOf(InvitationNotFoundException.class)
                .hasMessage("Invitation not found");
    }

    @Test
    void aResidentOfTheBuildingCannotUseASecondInvitationWhichStaysUnused() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());
        service.acceptInvitation(RESIDENT_ID, invitedTenant(building).token());
        IssuedInvitation second = invitedTenant(building);

        assertThatThrownBy(() -> service.acceptInvitation(RESIDENT_ID, second.token()))
                .isInstanceOf(AlreadyResidentException.class)
                .hasMessage("The user is already a resident of building " + building.getId());
        assertThat(invitationRepository.findByTokenHashForUpdate(tokens.hash(second.token())))
                .hasValueSatisfying(invitation -> assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING));
        assertThat(outbox.residentJoined).hasSize(1);
    }
}
