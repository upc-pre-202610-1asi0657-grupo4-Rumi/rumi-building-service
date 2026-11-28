package com.rumi.buildingmanagement.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResidentInvitationTest {

    static final Instant NOW = Instant.parse("2026-11-28T15:30:00Z");
    static final String HASH = "a".repeat(64);
    static final UUID BUILDING_ID = UUID.fromString("7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d");
    static final UUID ADMINISTRATOR_ID = UUID.fromString("c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f");

    static ResidentInvitation pending() {
        return ResidentInvitation.issue(UUID.randomUUID(), BUILDING_ID, OccupancyType.TENANT, HASH,
                ADMINISTRATOR_ID, NOW, Duration.ofDays(7));
    }

    @Test
    void anIssuedInvitationIsPendingUntilItExpires() {
        ResidentInvitation invitation = pending();

        assertThat(invitation.getOccupancy()).isEqualTo(OccupancyType.TENANT);
        assertThat(invitation.getInvitedBy()).isEqualTo(ADMINISTRATOR_ID);
        assertThat(invitation.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(invitation.statusAt(NOW)).isEqualTo(InvitationStatus.PENDING);
        assertThat(invitation.statusAt(NOW.plus(Duration.ofDays(7)).minusSeconds(1))).isEqualTo(InvitationStatus.PENDING);
        assertThat(invitation.statusAt(NOW.plus(Duration.ofDays(7)))).isEqualTo(InvitationStatus.EXPIRED);
        assertThat(invitation.getUsedAt()).isNull();
    }

    @Test
    void requiresTheSha256OfTheTokenAndAnOccupancy() {
        assertThatThrownBy(() -> ResidentInvitation.issue(UUID.randomUUID(), BUILDING_ID, OccupancyType.OWNER,
                "RUMI-7K2M9QXD", ADMINISTRATOR_ID, NOW, Duration.ofDays(7)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invitation token hash must have 64 characters");
        assertThatThrownBy(() -> ResidentInvitation.issue(UUID.randomUUID(), BUILDING_ID, null, HASH,
                ADMINISTRATOR_ID, NOW, Duration.ofDays(7)))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Occupancy type is required");
    }

    @Test
    void neverPrintsTheTokenHash() {
        assertThat(pending().toString()).doesNotContain(HASH);
    }
}
