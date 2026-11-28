package com.rumi.buildingmanagement.infrastructure.web;

import com.rumi.buildingmanagement.application.AlreadyResidentException;
import com.rumi.buildingmanagement.application.BuildingApplicationService;
import com.rumi.buildingmanagement.application.BuildingNotFoundException;
import com.rumi.buildingmanagement.application.InvitationNotFoundException;
import com.rumi.buildingmanagement.application.IssuedInvitation;
import com.rumi.buildingmanagement.application.NotBuildingAdministratorException;
import com.rumi.buildingmanagement.domain.model.BuildingResident;
import com.rumi.buildingmanagement.domain.model.InvitationAlreadyUsedException;
import com.rumi.buildingmanagement.domain.model.InvitationExpiredException;
import com.rumi.buildingmanagement.domain.model.OccupancyType;
import com.rumi.buildingmanagement.domain.model.ResidentInvitation;
import com.rumi.buildingmanagement.infrastructure.config.InvitationProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InvitationController.class)
@ExtendWith(OutputCaptureExtension.class)
@Import({InvitationDtoMapper.class, InvitationControllerTest.Settings.class})
class InvitationControllerTest {

    static final UUID BUILDING_ID = UUID.fromString("7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d");
    static final UUID ADMINISTRATOR_ID = UUID.fromString("c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f");
    static final Instant NOW = Instant.parse("2026-11-28T15:30:00Z");
    static final String TOKEN = "3q2-7wE5vL0nYk9sXc4R1aB8dF6gH2jK5mN7pQ9rS1t";
    static final String HASH = "f".repeat(64);
    private static final String INVITATION_JSON =
            "{\"buildingId\":\"" + BUILDING_ID + "\",\"occupancy\":\"OWNER\"}";

    @TestConfiguration
    static class Settings {

        @Bean
        InvitationProperties invitationProperties() {
            return new InvitationProperties(Duration.ofDays(7), "https://app.rumi.pe/invitacion");
        }

        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BuildingApplicationService buildingService;

    static RequestPostProcessor administrator() {
        return request -> {
            request.addHeader("X-User-Id", ADMINISTRATOR_ID.toString());
            request.addHeader("X-Role", "ADMINISTRATOR");
            return request;
        };
    }

    static ResidentInvitation invitation() {
        return ResidentInvitation.issue(UUID.fromString("b7e6d5c4-3a2b-4c1d-9e8f-7a6b5c4d3e2f"), BUILDING_ID,
                OccupancyType.OWNER, HASH, ADMINISTRATOR_ID, NOW, Duration.ofDays(7));
    }

    // --- Invite

    @Test
    void theAdministratorCreatesAnInvitationAndGetsItsTokenAndLinkOnce() throws Exception {
        when(buildingService.inviteResident(ADMINISTRATOR_ID, BUILDING_ID, OccupancyType.OWNER))
                .thenReturn(new IssuedInvitation(invitation(), TOKEN));

        mockMvc.perform(post("/api/v1/invitations").with(administrator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVITATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("b7e6d5c4-3a2b-4c1d-9e8f-7a6b5c4d3e2f"))
                .andExpect(jsonPath("$.buildingId").value(BUILDING_ID.toString()))
                .andExpect(jsonPath("$.occupancy").value("OWNER"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.createdAt").value("2026-11-28T15:30:00Z"))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-05T15:30:00Z"))
                .andExpect(jsonPath("$.token").value(TOKEN))
                .andExpect(jsonPath("$.invitationUrl").value("https://app.rumi.pe/invitacion#token=" + TOKEN))
                .andExpect(jsonPath("$.code").doesNotExist())
                .andExpect(content().string(not(containsString(HASH))));
    }

    @Test
    void anInvitationNeedsABuildingAndAnOccupancy() throws Exception {
        mockMvc.perform(post("/api/v1/invitations").with(administrator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.buildingId").value("must not be null"))
                .andExpect(jsonPath("$.errors.occupancy").value("must not be null"));

        verifyNoInteractions(buildingService);
    }

    @Test
    void anInvitationWithoutTheUserOfTheGatewayIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/invitations")
                        .header("X-Role", "ADMINISTRATOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVITATION_JSON))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(buildingService);
    }

    @Test
    void aResidentCannotInvite() throws Exception {
        mockMvc.perform(post("/api/v1/invitations")
                        .header("X-User-Id", ADMINISTRATOR_ID.toString())
                        .header("X-Role", "RESIDENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVITATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("This action is only for administrators"));

        verifyNoInteractions(buildingService);
    }

    @Test
    void theAdministratorOfAnotherBuildingCannotInvite() throws Exception {
        when(buildingService.inviteResident(ADMINISTRATOR_ID, BUILDING_ID, OccupancyType.OWNER))
                .thenThrow(new NotBuildingAdministratorException(BUILDING_ID));

        mockMvc.perform(post("/api/v1/invitations").with(administrator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVITATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail")
                        .value("Only the administrator of building " + BUILDING_ID + " can manage its invitations"));
    }

    @Test
    void returnsNotFoundWhenTheInvitedBuildingDoesNotExist() throws Exception {
        when(buildingService.inviteResident(ADMINISTRATOR_ID, BUILDING_ID, OccupancyType.OWNER))
                .thenThrow(new BuildingNotFoundException(BUILDING_ID));

        mockMvc.perform(post("/api/v1/invitations").with(administrator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVITATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Building " + BUILDING_ID + " was not found"));
    }

    // --- List

    @Test
    void listsTheInvitationsOfABuildingWithoutTheirTokens() throws Exception {
        when(buildingService.listInvitations(ADMINISTRATOR_ID, BUILDING_ID)).thenReturn(List.of(invitation()));

        mockMvc.perform(get("/api/v1/invitations").param("buildingId", BUILDING_ID.toString()).with(administrator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].occupancy").value("OWNER"))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].expiresAt").value("2026-12-05T15:30:00Z"))
                .andExpect(jsonPath("$[0].token").doesNotExist())
                .andExpect(jsonPath("$[0].code").doesNotExist())
                .andExpect(content().string(not(containsString(HASH))));
    }

    @Test
    void aResidentCannotListTheInvitations() throws Exception {
        mockMvc.perform(get("/api/v1/invitations").param("buildingId", BUILDING_ID.toString())
                        .header("X-User-Id", ADMINISTRATOR_ID.toString())
                        .header("X-Role", "RESIDENT"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(buildingService);
    }

    @Test
    void theAdministratorOfAnotherBuildingCannotListItsInvitations() throws Exception {
        when(buildingService.listInvitations(ADMINISTRATOR_ID, BUILDING_ID))
                .thenThrow(new NotBuildingAdministratorException(BUILDING_ID));

        mockMvc.perform(get("/api/v1/invitations").param("buildingId", BUILDING_ID.toString()).with(administrator()))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsAListRequestWithoutBuildingId() throws Exception {
        mockMvc.perform(get("/api/v1/invitations").with(administrator()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Required parameter 'buildingId' is not present."));

        verifyNoInteractions(buildingService);
    }

    @Test
    void rejectsAListRequestWithABuildingIdThatIsNotAUuid() throws Exception {
        mockMvc.perform(get("/api/v1/invitations").param("buildingId", "not-a-uuid").with(administrator()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Failed to convert 'buildingId' with value: 'not-a-uuid'"));
    }

    @Test
    void returnsNotFoundWhenListingTheInvitationsOfAnUnknownBuilding() throws Exception {
        when(buildingService.listInvitations(ADMINISTRATOR_ID, BUILDING_ID))
                .thenThrow(new BuildingNotFoundException(BUILDING_ID));

        mockMvc.perform(get("/api/v1/invitations").param("buildingId", BUILDING_ID.toString()).with(administrator()))
                .andExpect(status().isNotFound());
    }

    // --- Accept

    static final UUID RESIDENT_ID = UUID.fromString("d4e5f6a7-b8c9-4d0e-9f1a-2b3c4d5e6f70");
    private static final String ACCEPT_JSON = "{\"token\":\"" + TOKEN + "\"}";

    static RequestPostProcessor resident() {
        return request -> {
            request.addHeader("X-User-Id", RESIDENT_ID.toString());
            request.addHeader("X-Role", "RESIDENT");
            return request;
        };
    }

    @Test
    void aResidentAcceptsAnInvitationAndJoinsTheBuilding() throws Exception {
        when(buildingService.acceptInvitation(RESIDENT_ID, TOKEN)).thenReturn(new BuildingResident(
                BUILDING_ID, RESIDENT_ID, OccupancyType.OWNER, UUID.randomUUID(), NOW.plusSeconds(3600)));

        mockMvc.perform(post("/api/v1/invitations/accept").with(resident())
                        .contentType(MediaType.APPLICATION_JSON).content(ACCEPT_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buildingId").value(BUILDING_ID.toString()))
                .andExpect(jsonPath("$.occupancy").value("OWNER"))
                .andExpect(jsonPath("$.joinedAt").value("2026-11-28T16:30:00Z"))
                .andExpect(content().string(not(containsString(TOKEN))));
    }

    @Test
    void theTokenNeverReachesTheLogs(CapturedOutput output) throws Exception {
        when(buildingService.acceptInvitation(RESIDENT_ID, TOKEN)).thenThrow(new InvitationExpiredException());
        when(buildingService.inviteResident(ADMINISTRATOR_ID, BUILDING_ID, OccupancyType.OWNER))
                .thenReturn(new IssuedInvitation(invitation(), TOKEN));

        mockMvc.perform(post("/api/v1/invitations").with(administrator())
                .contentType(MediaType.APPLICATION_JSON).content(INVITATION_JSON));
        mockMvc.perform(post("/api/v1/invitations/accept").with(resident())
                .contentType(MediaType.APPLICATION_JSON).content(ACCEPT_JSON));

        assertThat(output.getAll()).doesNotContain(TOKEN).doesNotContain(HASH);
    }

    @Test
    void acceptingWithoutTheUserOfTheGatewayIsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/invitations/accept").header("X-Role", "RESIDENT")
                        .contentType(MediaType.APPLICATION_JSON).content(ACCEPT_JSON))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(buildingService);
    }

    @Test
    void anAdministratorCannotAcceptAnInvitation() throws Exception {
        mockMvc.perform(post("/api/v1/invitations/accept").with(administrator())
                        .contentType(MediaType.APPLICATION_JSON).content(ACCEPT_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("This action is only for residents"));

        verifyNoInteractions(buildingService);
    }

    @Test
    void acceptingNeedsAToken() throws Exception {
        mockMvc.perform(post("/api/v1/invitations/accept").with(resident())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.token").value("must not be blank"));

        verifyNoInteractions(buildingService);
    }

    @Test
    void anUnknownTokenIsNotFound() throws Exception {
        when(buildingService.acceptInvitation(RESIDENT_ID, TOKEN)).thenThrow(new InvitationNotFoundException());

        mockMvc.perform(post("/api/v1/invitations/accept").with(resident())
                        .contentType(MediaType.APPLICATION_JSON).content(ACCEPT_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Invitation not found"));
    }

    @Test
    void anExpiredInvitationIsGone() throws Exception {
        when(buildingService.acceptInvitation(RESIDENT_ID, TOKEN)).thenThrow(new InvitationExpiredException());

        mockMvc.perform(post("/api/v1/invitations/accept").with(resident())
                        .contentType(MediaType.APPLICATION_JSON).content(ACCEPT_JSON))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.detail").value("The invitation has expired"));
    }

    @Test
    void anInvitationUsedByAnotherUserIsAConflict() throws Exception {
        when(buildingService.acceptInvitation(RESIDENT_ID, TOKEN)).thenThrow(new InvitationAlreadyUsedException());

        mockMvc.perform(post("/api/v1/invitations/accept").with(resident())
                        .contentType(MediaType.APPLICATION_JSON).content(ACCEPT_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The invitation has already been used"));
    }

    @Test
    void aResidentOfTheBuildingGetsAConflict() throws Exception {
        when(buildingService.acceptInvitation(RESIDENT_ID, TOKEN)).thenThrow(new AlreadyResidentException(BUILDING_ID));

        mockMvc.perform(post("/api/v1/invitations/accept").with(resident())
                        .contentType(MediaType.APPLICATION_JSON).content(ACCEPT_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The user is already a resident of building " + BUILDING_ID));
    }
}
