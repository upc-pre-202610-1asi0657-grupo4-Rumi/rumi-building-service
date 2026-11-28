package com.rumi.buildingmanagement.application;

import com.rumi.buildingmanagement.BuildingFixtures;
import com.rumi.buildingmanagement.domain.event.BuildingEventOutbox;
import com.rumi.buildingmanagement.domain.event.BuildingRegistered;
import com.rumi.buildingmanagement.domain.model.Building;
import com.rumi.buildingmanagement.domain.model.BuildingStatus;
import com.rumi.buildingmanagement.domain.model.InvitationStatus;
import com.rumi.buildingmanagement.domain.model.OccupancyType;
import com.rumi.buildingmanagement.domain.model.ResidentInvitation;
import com.rumi.buildingmanagement.domain.model.Sensor;
import com.rumi.buildingmanagement.domain.model.SensorStatus;
import com.rumi.buildingmanagement.domain.model.SensorType;
import com.rumi.buildingmanagement.domain.repository.BuildingRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class BuildingApplicationServiceTest {

    private final BuildingRepository repository = new InMemoryBuildingRepository();
    private final InMemorySensorRepository sensorRepository = new InMemorySensorRepository();
    private final InMemoryResidentInvitationRepository invitationRepository =
            new InMemoryResidentInvitationRepository();
    private static final Instant NOW = Instant.parse("2026-11-28T06:00:00Z");

    private final FakeInvitationTokenGenerator tokens = new FakeInvitationTokenGenerator();
    private final List<BuildingRegistered> outbox = new ArrayList<>();
    private final BuildingEventOutbox eventOutbox = outbox::add;
    private final BuildingApplicationService service = new BuildingApplicationService(
            repository, sensorRepository, invitationRepository, tokens, new InvitationPolicy(Duration.ofDays(7)),
            eventOutbox,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void registeringABuildingAddsBuildingRegisteredToTheOutbox() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThat(outbox).singleElement().satisfies(event -> {
            assertThat(event.eventId()).isNotNull();
            assertThat(event.buildingId()).isEqualTo(building.getId());
            assertThat(event.administratorId()).isEqualTo(BuildingFixtures.ADMINISTRATOR_ID);
            assertThat(event.occurredAt()).isEqualTo(NOW);
        });
    }

    @Test
    void eachRegistrationGetsItsOwnEventId() {
        service.registerBuilding(BuildingFixtures.pendingBuilding());
        service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThat(outbox).extracting(BuildingRegistered::eventId).doesNotHaveDuplicates().hasSize(2);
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
    }

    @Test
    void theAdministratorOfAnotherBuildingCannotInvite() {
        Building building = service.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThatThrownBy(() -> service.inviteResident(STRANGER_ID, building.getId(), OccupancyType.TENANT))
                .isInstanceOf(NotBuildingAdministratorException.class)
                .hasMessage("Only the administrator of building " + building.getId() + " can manage its invitations");
        assertThat(invitationRepository.saved()).isEmpty();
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
}
