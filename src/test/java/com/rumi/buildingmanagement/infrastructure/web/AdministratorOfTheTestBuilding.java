package com.rumi.buildingmanagement.infrastructure.web;

import com.rumi.buildingmanagement.BuildingFixtures;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Every request of the test carries the headers that rumi-api-gateway sets for the administrator of
 * {@link #BUILDING_ID} (T11 rejects requests without them). The authorization itself is tested in
 * BuildingAuthorizationTest.
 */
@TestConfiguration(proxyBeanMethods = false)
class AdministratorOfTheTestBuilding {

    static final UUID BUILDING_ID = UUID.fromString("7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d");

    @Bean
    MockMvcBuilderCustomizer gatewayHeaders() {
        return builder -> builder.defaultRequest(get("/")
                .header("X-User-Id", BuildingFixtures.ADMINISTRATOR_ID.toString())
                .header("X-Role", "ADMINISTRATOR")
                .header("X-Building-Id", BUILDING_ID.toString()));
    }
}
