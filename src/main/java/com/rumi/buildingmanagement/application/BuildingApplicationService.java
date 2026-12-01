package com.rumi.buildingmanagement.application;

import com.rumi.buildingmanagement.domain.event.InvitationCreated;
import com.rumi.buildingmanagement.domain.event.BuildingEventOutbox;
import com.rumi.buildingmanagement.domain.event.BuildingRegistered;
import com.rumi.buildingmanagement.domain.event.ResidentJoinedBuilding;
import com.rumi.buildingmanagement.domain.model.Building;
import com.rumi.buildingmanagement.domain.model.BuildingResident;
import com.rumi.buildingmanagement.domain.model.OccupancyType;
import com.rumi.buildingmanagement.domain.model.ResidentInvitation;
import com.rumi.buildingmanagement.domain.model.Sensor;
import com.rumi.buildingmanagement.domain.model.SensorStatus;
import com.rumi.buildingmanagement.domain.model.SensorType;
import com.rumi.buildingmanagement.domain.repository.BuildingRepository;
import com.rumi.buildingmanagement.domain.repository.BuildingResidentRepository;
import com.rumi.buildingmanagement.domain.repository.ResidentInvitationRepository;
import com.rumi.buildingmanagement.domain.repository.SensorRepository;
import com.rumi.buildingmanagement.domain.service.GeneratedInvitationToken;
import com.rumi.buildingmanagement.domain.service.InvitationTokenGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class BuildingApplicationService {

    private final BuildingRepository buildingRepository;
    private final SensorRepository sensorRepository;
    private final ResidentInvitationRepository invitationRepository;
    private final BuildingResidentRepository residentRepository;
    private final InvitationTokenGenerator invitationTokenGenerator;
    private final InvitationPolicy invitationPolicy;
    private final BuildingEventOutbox eventOutbox;
    private final Clock clock;

    public BuildingApplicationService(
            BuildingRepository buildingRepository,
            SensorRepository sensorRepository,
            ResidentInvitationRepository invitationRepository,
            BuildingResidentRepository residentRepository,
            InvitationTokenGenerator invitationTokenGenerator,
            InvitationPolicy invitationPolicy,
            BuildingEventOutbox eventOutbox,
            Clock clock
    ) {
        this.buildingRepository = buildingRepository;
        this.sensorRepository = sensorRepository;
        this.invitationRepository = invitationRepository;
        this.residentRepository = residentRepository;
        this.invitationTokenGenerator = invitationTokenGenerator;
        this.invitationPolicy = invitationPolicy;
        this.eventOutbox = eventOutbox;
        this.clock = clock;
    }

    public Optional<Building> findBuildingById(UUID buildingId) {
        return buildingRepository.findById(buildingId);
    }

    public Building getBuilding(UUID buildingId) {
        return buildingRepository.findById(buildingId)
                .orElseThrow(() -> new BuildingNotFoundException(buildingId));
    }

    /**
     * Lists the registered buildings, optionally only those of one administrator.
     */
    public List<Building> listBuildings(UUID administratorUserId) {
        if (administratorUserId == null) {
            return buildingRepository.findAll();
        }
        return buildingRepository.findByAdministratorUserId(administratorUserId);
    }

    /**
     * Stores the building and, in the same transaction, the BuildingRegistered event in the outbox, so that IAM
     * links the administrator to the building even if the broker is down right now.
     */
    @Transactional
    public Building registerBuilding(Building building) {
        Building saved = buildingRepository.save(building);
        eventOutbox.add(BuildingRegistered.of(saved, UUID.randomUUID(), Timestamps.now(clock)));
        return saved;
    }

    @Transactional
    public Sensor registerSensor(UUID buildingId, String zone, SensorType type) {
        Building building = getBuilding(buildingId);
        return sensorRepository.save(building.registerSensor(zone, type));
    }

    public List<Sensor> listSensors(UUID buildingId) {
        Building building = getBuilding(buildingId);
        return sensorRepository.findByBuildingId(building.getId());
    }

    public Optional<Sensor> findSensor(UUID sensorId) {
        return sensorRepository.findById(sensorId);
    }

    /**
     * Changes the status of a sensor. The first sensor that becomes active activates its building.
     */
    @Transactional
    public Sensor updateSensorStatus(UUID sensorId, SensorStatus status) {
        Sensor sensor = sensorRepository.findById(sensorId)
                .orElseThrow(() -> new SensorNotFoundException(sensorId));
        sensor.changeStatus(status);
        Sensor savedSensor = sensorRepository.save(sensor);

        if (savedSensor.isActive()) {
            Building building = getBuilding(savedSensor.getBuildingId());
            if (building.isPendingSensors()) {
                building.activate();
                buildingRepository.save(building);
            }
        }
        return savedSensor;
    }

    /**
     * Generates an invitation with a code that no other invitation uses.
     */
    /**
     * Creates an invitation of the building's administrator (US06). Only the hash of its token is stored; the
     * token is returned once, for the administrator to share with the resident.
     *
     * @throws NotBuildingAdministratorException if {@code administratorId} does not administer the building
     */
    @Transactional
    public IssuedInvitation inviteResident(UUID administratorId, UUID buildingId, OccupancyType occupancy) {
        Building building = administeredBuilding(administratorId, buildingId);
        GeneratedInvitationToken token = invitationTokenGenerator.generate();
        ResidentInvitation invitation = invitationRepository.save(building.generateInvitation(
                occupancy, token.hash(), Timestamps.now(clock), invitationPolicy.timeToLive()));
        eventOutbox.add(InvitationCreated.of(invitation, UUID.randomUUID()));
        return new IssuedInvitation(invitation, token.token());
    }

    /**
     * Lists the invitations of the building, newest first, for its administrator.
     */
    public List<ResidentInvitation> listInvitations(UUID administratorId, UUID buildingId) {
        Building building = administeredBuilding(administratorId, buildingId);
        return invitationRepository.findByBuildingId(building.getId());
    }

    /** Lists resident memberships of one of the administrator's buildings, oldest first. */
    public List<BuildingResident> listResidents(UUID administratorId, UUID buildingId) {
        Building building = administeredBuilding(administratorId, buildingId);
        return residentRepository.findByBuildingId(building.getId());
    }

    /**
     * The resident accepts an invitation with its token (US06). In one transaction the invitation is marked as used,
     * the resident joins the building and ResidentJoinedBuilding is stored in the outbox. Accepting again with the
     * same token returns the same membership and publishes nothing.
     *
     * @throws InvitationNotFoundException if no invitation has the token
     * @throws AlreadyResidentException    if the resident already belongs to the building
     */
    @Transactional
    public BuildingResident acceptInvitation(UUID residentId, String token) {
        ResidentInvitation invitation = invitationRepository
                .findByTokenHashForUpdate(invitationTokenGenerator.hash(token))
                .orElseThrow(InvitationNotFoundException::new);
        Optional<BuildingResident> membership = residentRepository.find(invitation.getBuildingId(), residentId);
        if (invitation.wasAcceptedBy(residentId) && membership.isPresent()) {
            return membership.get();
        }
        if (membership.isPresent()) {
            throw new AlreadyResidentException(invitation.getBuildingId());
        }
        invitation.accept(residentId, Timestamps.now(clock));
        invitationRepository.save(invitation);
        BuildingResident resident = residentRepository.save(BuildingResident.joinedWith(invitation));
        eventOutbox.add(ResidentJoinedBuilding.of(resident, UUID.randomUUID()));
        return resident;
    }

    private Building administeredBuilding(UUID administratorId, UUID buildingId) {
        Building building = getBuilding(buildingId);
        if (!building.isAdministeredBy(administratorId)) {
            throw new NotBuildingAdministratorException(buildingId);
        }
        return building;
    }

}
