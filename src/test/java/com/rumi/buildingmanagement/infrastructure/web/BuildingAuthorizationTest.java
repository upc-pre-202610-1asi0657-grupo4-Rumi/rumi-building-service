package com.rumi.buildingmanagement.infrastructure.web;

import com.rumi.buildingmanagement.BuildingFixtures;
import com.rumi.buildingmanagement.application.BuildingApplicationService;
import com.rumi.buildingmanagement.domain.model.Building;
import com.rumi.buildingmanagement.domain.model.BuildingStatus;
import com.rumi.buildingmanagement.domain.model.Sensor;
import com.rumi.buildingmanagement.domain.model.SensorStatus;
import com.rumi.buildingmanagement.domain.model.SensorType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T11: a user reaches only the buildings of its token (X-Building-Id). Each test was written against the code
 * before the fix and failed there: every building and sensor was open to any user, or to anyone without headers.
 */
@WebMvcTest({BuildingController.class, SensorController.class})
@Import({BuildingDtoMapper.class, SensorDtoMapper.class})
class BuildingAuthorizationTest {

    private static final UUID USER_ID = UUID.fromString("c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f");
    private static final UUID OWN_BUILDING = UUID.fromString("7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d");
    private static final UUID OTHER_BUILDING = UUID.fromString("9f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a");
    private static final String SENSOR_JSON = "{\"zone\":\"FLOOR-3-NORTH\",\"type\":\"ACCELEROMETER\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BuildingApplicationService buildingService;

    @Test
    void withoutIdentityEveryBuildingRouteAnswersUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/buildings")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/buildings/{id}", OWN_BUILDING)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/buildings/{id}/sensors", OWN_BUILDING)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/buildings/{id}/residents", OWN_BUILDING)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/buildings/{id}/sensors", OWN_BUILDING)
                .contentType(MediaType.APPLICATION_JSON).content(SENSOR_JSON)).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/sensors/{id}/status", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(buildingService);
    }

    @Test
    void theListHoldsOnlyTheBuildingsOfTheToken() throws Exception {
        Building own = new Building(OWN_BUILDING, BuildingFixtures.profile(),
                BuildingStatus.ACTIVE, USER_ID);
        Building other = new Building(OTHER_BUILDING, BuildingFixtures.profile(),
                BuildingStatus.ACTIVE, UUID.randomUUID());
        when(buildingService.listBuildings(null)).thenReturn(List.of(own, other));

        mockMvc.perform(as("RESIDENT", get("/api/v1/buildings")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(OWN_BUILDING.toString()));
    }

    @Test
    void aBuildingThatIsNotInTheTokenIsForbiddenWithoutReadingIt() throws Exception {
        mockMvc.perform(as("ADMINISTRATOR", get("/api/v1/buildings/{id}", OTHER_BUILDING)))
                .andExpect(status().isForbidden());
        mockMvc.perform(as("RESIDENT", get("/api/v1/buildings/{id}/sensors", OTHER_BUILDING)))
                .andExpect(status().isForbidden());
        mockMvc.perform(as("RESIDENT", get("/api/v1/buildings/{id}/residents", OWN_BUILDING)))
                .andExpect(status().isForbidden());
        mockMvc.perform(as("ADMINISTRATOR", post("/api/v1/buildings/{id}/sensors", OTHER_BUILDING))
                        .contentType(MediaType.APPLICATION_JSON).content(SENSOR_JSON))
                .andExpect(status().isForbidden());
        verifyNoInteractions(buildingService);
    }

    @Test
    void aResidentReadsItsBuildingButCannotRegisterSensors() throws Exception {
        when(buildingService.getBuilding(OWN_BUILDING)).thenReturn(new Building(OWN_BUILDING,
                BuildingFixtures.profile(), BuildingStatus.ACTIVE,
                UUID.randomUUID()));

        mockMvc.perform(as("RESIDENT", get("/api/v1/buildings/{id}", OWN_BUILDING))).andExpect(status().isOk());
        mockMvc.perform(as("RESIDENT", post("/api/v1/buildings/{id}/sensors", OWN_BUILDING))
                        .contentType(MediaType.APPLICATION_JSON).content(SENSOR_JSON))
                .andExpect(status().isForbidden());
        verify(buildingService, never()).registerSensor(any(), any(), any());
    }

    @Test
    void aSensorOfAnotherBuildingIsNotFoundAndKeepsItsStatus() throws Exception {
        UUID sensorId = UUID.randomUUID();
        when(buildingService.findSensor(sensorId)).thenReturn(Optional.of(
                Sensor.register(sensorId, OTHER_BUILDING, "FLOOR-1", SensorType.ACCELEROMETER)));

        mockMvc.perform(as("ADMINISTRATOR", patch("/api/v1/sensors/{id}/status", sensorId))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isNotFound());
        verify(buildingService, never()).updateSensorStatus(any(), any(SensorStatus.class));
    }

    @Test
    void anotherRoleReachesNoBuilding() throws Exception {
        mockMvc.perform(withHeaders("PLATFORM_ADMIN", get("/api/v1/buildings/{id}", OWN_BUILDING)))
                .andExpect(status().isForbidden());
        mockMvc.perform(withHeaders("PLATFORM_ADMIN", get("/api/v1/buildings"))).andExpect(status().isForbidden());
        mockMvc.perform(withHeaders("PLATFORM_ADMIN", get("/api/v1/buildings/{id}/residents", OWN_BUILDING)))
                .andExpect(status().isForbidden());
    }

    /** A user of OWN_BUILDING with that role. */
    private static MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) {
        return withHeaders(role, request);
    }

    private static MockHttpServletRequestBuilder withHeaders(String role, MockHttpServletRequestBuilder request) {
        return request.header("X-User-Id", USER_ID.toString()).header("X-Role", role)
                .header("X-Building-Id", OWN_BUILDING.toString());
    }
}
