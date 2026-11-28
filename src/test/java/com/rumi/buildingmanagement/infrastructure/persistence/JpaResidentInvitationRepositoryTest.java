package com.rumi.buildingmanagement.infrastructure.persistence;

import com.rumi.buildingmanagement.BuildingFixtures;
import com.rumi.buildingmanagement.domain.model.Building;
import com.rumi.buildingmanagement.domain.model.InvitationStatus;
import com.rumi.buildingmanagement.domain.model.OccupancyType;
import com.rumi.buildingmanagement.domain.model.ResidentInvitation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({JpaBuildingRepository.class, JpaResidentInvitationRepository.class})
class JpaResidentInvitationRepositoryTest {

    private static final Instant CREATED_AT = Instant.parse("2026-10-06T15:30:00Z");
    private static final Duration TTL = Duration.ofDays(7);

    @Autowired
    private JpaBuildingRepository buildingRepository;

    @Autowired
    private JpaResidentInvitationRepository invitationRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void savesAnInvitationLinkedToItsBuildingWithTheHashOfItsToken() {
        Building building = buildingRepository.save(BuildingFixtures.pendingBuilding());
        ResidentInvitation invitation = building.generateInvitation(OccupancyType.TENANT, hash('1'), CREATED_AT, TTL);

        invitationRepository.save(invitation);
        entityManager.flush();
        entityManager.clear();

        ResidentInvitation stored = invitationRepository.findByBuildingId(building.getId()).getFirst();
        assertThat(stored.getId()).isEqualTo(invitation.getId());
        assertThat(stored.getBuildingId()).isEqualTo(building.getId());
        assertThat(stored.getOccupancy()).isEqualTo(OccupancyType.TENANT);
        assertThat(stored.getTokenHash()).isEqualTo(hash('1'));
        assertThat(stored.getInvitedBy()).isEqualTo(BuildingFixtures.ADMINISTRATOR_ID);
        assertThat(stored.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(stored.getCreatedAt()).isEqualTo(CREATED_AT);
        assertThat(stored.getExpiresAt()).isEqualTo(CREATED_AT.plus(TTL));
        assertThat(stored.getUsedAt()).isNull();
        assertThat(stored.getUsedBy()).isNull();
    }

    @Test
    void findsTheInvitationsOfABuildingNewestFirst() {
        Building building = buildingRepository.save(BuildingFixtures.pendingBuilding());
        Building other = buildingRepository.save(BuildingFixtures.pendingBuilding());
        ResidentInvitation older = invitationRepository.save(
                building.generateInvitation(OccupancyType.OWNER, hash('1'), CREATED_AT, TTL));
        ResidentInvitation newer = invitationRepository.save(
                building.generateInvitation(OccupancyType.OWNER, hash('2'), CREATED_AT.plusSeconds(60), TTL));
        invitationRepository.save(other.generateInvitation(OccupancyType.OWNER, hash('3'), CREATED_AT, TTL));
        entityManager.flush();
        entityManager.clear();

        assertThat(invitationRepository.findByBuildingId(building.getId()))
                .extracting(ResidentInvitation::getId)
                .containsExactly(newer.getId(), older.getId());
    }

    private static String hash(char digit) {
        return String.valueOf(digit).repeat(64);
    }
}
