package com.rumi.buildingmanagement.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rumi.buildingmanagement.infrastructure.messaging.outbox.OutboxEventJpaEntity;
import com.rumi.buildingmanagement.infrastructure.messaging.outbox.SpringDataOutboxEventRepository;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class BuildingStepDefinitions {

    private final BuildingIntegrationTestConfiguration context;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private ResponseEntity<String> response;
    private UUID buildingId;
    private UUID administratorId;
    private String invitationToken;
    private UUID residentId;

    @Autowired
    private SpringDataOutboxEventRepository outboxEvents;

    public BuildingStepDefinitions(BuildingIntegrationTestConfiguration context) {
        this.context = context;
    }

    @Before
    public void resetScenarioState() {
        response = null;
        buildingId = null;
    }

    @When("I register a building named {string} for administrator {string}")
    public void registerBuilding(String name, String administratorId) {
        postBuilding(name, UUID.fromString(administratorId));
    }

    @When("I register a building named {string} without a signed-in user")
    public void registerWithoutUser(String name) {
        postBuilding(name, null);
    }

    @Then("the request is rejected with status {int}")
    public void requestIsRejected(int status) {
        assertThat(response.getStatusCode().value()).isEqualTo(status);
    }

    @Then("a {string} event for the building and its administrator waits in the outbox")
    public void eventWaitsInTheOutbox(String eventType) throws Exception {
        OutboxEventJpaEntity event = outboxEvents.findAll().stream()
                .filter(candidate -> candidate.getAggregateId().equals(buildingId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No outbox event for building " + buildingId));
        assertThat(event.getEventType()).isEqualTo(eventType);
        assertThat(event.getPublishedAt()).isNull();
        JsonNode payload = objectMapper.readTree(event.getPayload());
        assertThat(payload.get("eventId").asText()).isEqualTo(event.getEventId().toString());
        assertThat(payload.get("buildingId").asText()).isEqualTo(buildingId.toString());
        assertThat(payload.get("administratorId").asText()).isEqualTo(administratorId.toString());
        assertThat(payload.get("occurredAt").asText()).isNotBlank();
    }

    @Given("I have registered a building named {string}")
    public void haveRegisteredBuilding(String name) {
        postBuilding(name, UUID.randomUUID());
        assertThat(response.getStatusCode().value()).isEqualTo(201);
    }

    @When("I generate a resident invitation for that building")
    public void generateInvitation() {
        response = post("/api/v1/invitations",
                "{\"buildingId\":\"" + buildingId + "\",\"occupancy\":\"TENANT\"}", administratorHeaders());
        if (response.getStatusCode().value() == 201) {
            try {
                invitationToken = objectMapper.readTree(response.getBody()).get("token").asText();
            } catch (Exception exception) {
                throw new AssertionError("Could not read the invitation token", exception);
            }
        }
    }

    @When("a resident accepts the invitation")
    public void aResidentAccepts() {
        residentId = UUID.randomUUID();
        response = post("/api/v1/invitations/accept", "{\"token\":\"" + invitationToken + "\"}",
                residentHeaders(residentId));
    }

    @When("another resident accepts the same invitation")
    public void anotherResidentAccepts() {
        response = post("/api/v1/invitations/accept", "{\"token\":\"" + invitationToken + "\"}",
                residentHeaders(UUID.randomUUID()));
    }

    @Then("the resident joined the building as {string}")
    public void theResidentJoined(String occupancy) throws Exception {
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.get("buildingId").asText()).isEqualTo(buildingId.toString());
        assertThat(body.get("occupancy").asText()).isEqualTo(occupancy);
    }

    @Then("a {string} event for the building and the resident waits in the outbox")
    public void residentEventWaitsInTheOutbox(String eventType) throws Exception {
        OutboxEventJpaEntity event = outboxEvents.findAll().stream()
                .filter(candidate -> candidate.getAggregateId().equals(buildingId))
                .filter(candidate -> candidate.getEventType().equals(eventType))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No " + eventType + " for building " + buildingId));
        assertThat(event.getPublishedAt()).isNull();
        JsonNode payload = objectMapper.readTree(event.getPayload());
        assertThat(payload.get("eventId").asText()).isEqualTo(event.getEventId().toString());
        assertThat(payload.get("residentId").asText()).isEqualTo(residentId.toString());
        assertThat(payload.get("occupancy").asText()).isEqualTo("TENANT");
        assertThat(payload.has("invitationId")).isTrue();
    }

    @When("I register an {string} sensor in zone {string}")
    public void registerSensor(String type, String zone) {
        response = post("/api/v1/buildings/" + buildingId + "/sensors",
                "{\"zone\":\"" + zone + "\",\"type\":\"" + type + "\"}", administratorHeaders());
    }

    @Then("the building response has status {int} and state {string}")
    public void checkBuildingResponse(int status, String state) throws Exception {
        assertThat(response.getStatusCode().value()).isEqualTo(status);
        JsonNode body = objectMapper.readTree(response.getBody());
        buildingId = UUID.fromString(body.get("id").asText());
        assertThat(body.get("status").asText()).isEqualTo(state);
    }

    @Then("the registered building can be retrieved from the service")
    public void retrieveBuilding() {
        response = context.http.exchange(context.url("/api/v1/buildings/" + buildingId), HttpMethod.GET,
                new HttpEntity<>(administratorHeaders()), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
    }

    @Then("the invitation response has status {int} and state {string}")
    public void checkInvitationResponse(int status, String state) throws Exception {
        assertThat(response.getStatusCode().value()).isEqualTo(status);
        assertThat(objectMapper.readTree(response.getBody()).get("status").asText()).isEqualTo(state);
    }

    @Then("the invitation is listed for that building")
    public void invitationIsListed() throws Exception {
        response = context.http.exchange(context.url("/api/v1/invitations?buildingId=" + buildingId),
                HttpMethod.GET, new HttpEntity<>(administratorHeaders()), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        JsonNode invitations = objectMapper.readTree(response.getBody());
        assertThat(invitations).hasSize(1);
        assertThat(invitations.get(0).has("token")).isFalse();
    }

    @Then("the sensor response has status {int} and state {string}")
    public void checkSensorResponse(int status, String state) throws Exception {
        assertThat(response.getStatusCode().value()).isEqualTo(status);
        assertThat(objectMapper.readTree(response.getBody()).get("status").asText()).isEqualTo(state);
    }

    @Then("the sensor is listed for that building")
    public void sensorIsListed() throws Exception {
        response = context.http.exchange(context.url("/api/v1/buildings/" + buildingId + "/sensors"),
                HttpMethod.GET, new HttpEntity<>(administratorHeaders()), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(objectMapper.readTree(response.getBody())).hasSize(1);
    }

    private static HttpHeaders residentHeaders(UUID userId) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-User-Id", userId.toString());
        headers.set("X-Role", "RESIDENT");
        return headers;
    }

    /** The administrator, with its building in X-Building-Id as the gateway sends it after the token reissue. */
    private HttpHeaders administratorHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-User-Id", administratorId.toString());
        headers.set("X-Role", "ADMINISTRATOR");
        if (buildingId != null) {
            headers.set("X-Building-Id", buildingId.toString());
        }
        return headers;
    }

    private void postBuilding(String name, UUID administratorId) {
        this.administratorId = administratorId;
        HttpHeaders identity = new HttpHeaders();
        if (administratorId != null) {
            identity.set("X-User-Id", administratorId.toString());
        }
        identity.set("X-Role", "ADMINISTRATOR");
        response = post("/api/v1/buildings", "{\"name\":\"" + name
                + "\",\"address\":\"Av. Prueba 123\",\"floors\":8,\"constructionYear\":2018,"
                + "\"units\":24}", identity);
        if (response.getStatusCode().value() == 201) {
            try {
                buildingId = UUID.fromString(objectMapper.readTree(response.getBody()).get("id").asText());
            } catch (Exception exception) {
                throw new AssertionError("Could not read the created building id", exception);
            }
        }
    }

    private ResponseEntity<String> post(String path, String json, HttpHeaders headers) {
        headers.setContentType(MediaType.APPLICATION_JSON);
        return context.http.exchange(context.url(path), HttpMethod.POST, new HttpEntity<>(json, headers), String.class);
    }
}
