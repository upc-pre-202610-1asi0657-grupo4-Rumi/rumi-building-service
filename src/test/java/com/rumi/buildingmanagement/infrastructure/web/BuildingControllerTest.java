package com.rumi.buildingmanagement.infrastructure.web;

import com.rumi.buildingmanagement.BuildingFixtures;
import com.rumi.buildingmanagement.application.BuildingApplicationService;
import com.rumi.buildingmanagement.application.BuildingNotFoundException;
import com.rumi.buildingmanagement.domain.model.Building;
import com.rumi.buildingmanagement.domain.model.BuildingResident;
import com.rumi.buildingmanagement.domain.model.OccupancyType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BuildingController.class)
@Import({BuildingDtoMapper.class, AdministratorOfTheTestBuilding.class})
class BuildingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String ADMINISTRATOR_ID = BuildingFixtures.ADMINISTRATOR_ID.toString();

    @MockitoBean
    private BuildingApplicationService buildingService;

    @Test
    void registersABuildingAndReturnsItWithStatusCreated() throws Exception {
        when(buildingService.registerBuilding(any(Building.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/v1/buildings")
                        .header("X-User-Id", ADMINISTRATOR_ID)
                        .header("X-Role", "ADMINISTRATOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BuildingFixtures.BUILDING_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Torre Miraflores"))
                .andExpect(jsonPath("$.address").value("Av. Larco 1234, Miraflores"))
                .andExpect(jsonPath("$.floors").value(12))
                .andExpect(jsonPath("$.constructionYear").value(2015))
                .andExpect(jsonPath("$.units").value(48))
                .andExpect(jsonPath("$.status").value("PENDING_SENSORS"))
                .andExpect(jsonPath("$.administratorUserId").value("c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f"));
    }

    @Test
    void theAdministratorComesFromTheGatewayAndNotFromTheBody() throws Exception {
        UUID signedIn = UUID.fromString("0e5a7c9b-1d3f-4b6a-8c2e-4f6a8b0c2d4e");
        when(buildingService.registerBuilding(any(Building.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        String bodyWithLegacyAdministrator = BuildingFixtures.BUILDING_JSON.replace(
                "\"units\": 48", "\"units\": 48, \"administratorUserId\": \"" + ADMINISTRATOR_ID + "\"");

        mockMvc.perform(post("/api/v1/buildings")
                        .header("X-User-Id", signedIn.toString())
                        .header("X-Role", "ADMINISTRATOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithLegacyAdministrator))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.administratorUserId").value(signedIn.toString()));

        verify(buildingService).registerBuilding(argThat(building ->
                building.getAdministratorUserId().equals(signedIn)));
    }

    @Test
    void rejectsARegistrationWithoutUserWithUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/buildings")
                        // Blank, so the default header of the test administrator does not apply.
                        .header("X-User-Id", "")
                        .header("X-Role", "ADMINISTRATOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BuildingFixtures.BUILDING_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail")
                        .value("The request has no valid X-User-Id header from the API gateway"));

        verifyNoInteractions(buildingService);
    }

    @Test
    void rejectsARegistrationWithAMalformedUserWithUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/buildings")
                        .header("X-User-Id", "1-2-3-4-5")
                        .header("X-Role", "ADMINISTRATOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BuildingFixtures.BUILDING_JSON))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(buildingService);
    }

    @Test
    void rejectsARegistrationByAResidentWithForbidden() throws Exception {
        mockMvc.perform(post("/api/v1/buildings")
                        .header("X-User-Id", ADMINISTRATOR_ID)
                        .header("X-Role", "RESIDENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BuildingFixtures.BUILDING_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("This action is only for administrators"));

        verifyNoInteractions(buildingService);
    }

    @Test
    void rejectsABlankNameWithABadRequestProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/buildings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BuildingFixtures.BUILDING_JSON.replace("Torre Miraflores", " ")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.instance").value("/api/v1/buildings"))
                .andExpect(jsonPath("$.errors.name").value("must not be blank"));

        verifyNoInteractions(buildingService);
    }

    @Test
    void rejectsAMissingAddressWithABadRequestProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/buildings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Torre Miraflores\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.address").value("must not be blank"))
                .andExpect(jsonPath("$.errors.floors").value("must not be null"))
                .andExpect(jsonPath("$.errors.administratorUserId").doesNotExist());
    }

    @Test
    void rejectsAMalformedBodyWithABadRequestProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/buildings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Failed to read request"));
    }

    @Test
    void listsTheRegisteredBuildings() throws Exception {
        Building building = testBuilding();
        when(buildingService.listBuildings(null)).thenReturn(List.of(building));

        mockMvc.perform(get("/api/v1/buildings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(building.getId().toString()))
                .andExpect(jsonPath("$[0].name").value("Torre Miraflores"))
                .andExpect(jsonPath("$[0].status").value("PENDING_SENSORS"));
    }

    @Test
    void filtersTheBuildingsByAdministrator() throws Exception {
        when(buildingService.listBuildings(BuildingFixtures.ADMINISTRATOR_ID)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/buildings")
                        .param("administratorUserId", BuildingFixtures.ADMINISTRATOR_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsAnAdministratorIdThatIsNotAUuid() throws Exception {
        mockMvc.perform(get("/api/v1/buildings").param("administratorUserId", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(
                        "Failed to convert 'administratorUserId' with value: 'not-a-uuid'"));
    }

    @Test
    void returnsABuildingByItsId() throws Exception {
        Building building = testBuilding();
        when(buildingService.getBuilding(building.getId())).thenReturn(building);

        mockMvc.perform(get("/api/v1/buildings/{buildingId}", building.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(building.getId().toString()))
                .andExpect(jsonPath("$.address").value("Av. Larco 1234, Miraflores"));
    }

    @Test
    void listsTheResidentsOfABuildingForItsAdministrator() throws Exception {
        UUID buildingId = AdministratorOfTheTestBuilding.BUILDING_ID;
        UUID residentId = UUID.randomUUID();
        when(buildingService.listResidents(BuildingFixtures.ADMINISTRATOR_ID, buildingId)).thenReturn(List.of(
                new BuildingResident(buildingId, residentId, OccupancyType.TENANT, UUID.randomUUID(),
                        java.time.Instant.parse("2026-11-28T06:00:00Z"))));

        mockMvc.perform(get("/api/v1/buildings/{buildingId}/residents", buildingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(residentId.toString()))
                .andExpect(jsonPath("$[0].occupancy").value("TENANT"))
                .andExpect(jsonPath("$[0].joinedAt").value("2026-11-28T06:00:00Z"));
    }

    @Test
    void returnsNotFoundForAnUnknownBuilding() throws Exception {
        // In the token (a building registered a moment ago) but not in the database.
        UUID buildingId = AdministratorOfTheTestBuilding.BUILDING_ID;
        when(buildingService.getBuilding(buildingId)).thenThrow(new BuildingNotFoundException(buildingId));

        mockMvc.perform(get("/api/v1/buildings/{buildingId}", buildingId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("Building " + buildingId + " was not found"))
                .andExpect(jsonPath("$.instance").value("/api/v1/buildings/" + buildingId));
    }

    @Test
    void rejectsABuildingIdThatIsNotAUuid() throws Exception {
        mockMvc.perform(get("/api/v1/buildings/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Failed to convert 'buildingId' with value: 'not-a-uuid'"));
    }

    private static Building testBuilding() {
        return Building.register(AdministratorOfTheTestBuilding.BUILDING_ID, BuildingFixtures.profile(),
                BuildingFixtures.ADMINISTRATOR_ID);
    }
}
