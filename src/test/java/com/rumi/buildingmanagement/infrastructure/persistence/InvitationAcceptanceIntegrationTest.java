package com.rumi.buildingmanagement.infrastructure.persistence;

import com.rumi.buildingmanagement.BuildingFixtures;
import com.rumi.buildingmanagement.application.BuildingApplicationService;
import com.rumi.buildingmanagement.application.IssuedInvitation;
import com.rumi.buildingmanagement.domain.model.Building;
import com.rumi.buildingmanagement.domain.model.InvitationAlreadyUsedException;
import com.rumi.buildingmanagement.domain.model.OccupancyType;
import com.rumi.buildingmanagement.infrastructure.messaging.outbox.SpringDataOutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Two residents accept the same invitation at the same time, on PostgreSQL with the tables of docs/schema.sql:
 * the row lock on the invitation lets one of them in and the other one gets a conflict.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:docs/schema.sql",
        "spring.jpa.hibernate.ddl-auto=validate",
        "rumi.messaging.enabled=false",
        "rumi.outbox.relay.enabled=false"
})
class InvitationAcceptanceIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("buildingsdb")
            .withUsername("rumi")
            .withPassword("rumi");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configureDataSource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private BuildingApplicationService buildingService;

    @Autowired
    private SpringDataOutboxEventRepository outboxEvents;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void twoResidentsAcceptingTheSameTokenAtOnceProduceOneMembershipAndOneEvent() throws Exception {
        Building building = buildingService.registerBuilding(BuildingFixtures.pendingBuilding());
        IssuedInvitation issued = buildingService.inviteResident(
                BuildingFixtures.ADMINISTRATOR_ID, building.getId(), OccupancyType.OWNER);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Object> accept = () -> {
            start.await(10, TimeUnit.SECONDS);
            return buildingService.acceptInvitation(UUID.randomUUID(), issued.token());
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Throwable> failures = new ArrayList<>();
        int accepted = 0;
        try {
            Future<Object> first = executor.submit(accept);
            Future<Object> second = executor.submit(accept);
            start.countDown();
            for (Future<Object> result : List.of(first, second)) {
                try {
                    result.get(30, TimeUnit.SECONDS);
                    accepted++;
                } catch (ExecutionException failure) {
                    failures.add(failure.getCause());
                }
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(accepted).isEqualTo(1);
        assertThat(failures).singleElement().isInstanceOf(InvitationAlreadyUsedException.class);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM building_residents WHERE building_id = ?",
                Integer.class, building.getId())).isEqualTo(1);
        assertThat(outboxEvents.findAll())
                .filteredOn(event -> event.getEventType().equals("ResidentJoinedBuilding"))
                .filteredOn(event -> event.getAggregateId().equals(building.getId()))
                .hasSize(1);
    }
}
