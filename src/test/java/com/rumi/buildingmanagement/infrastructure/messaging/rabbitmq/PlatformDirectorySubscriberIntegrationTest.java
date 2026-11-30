package com.rumi.buildingmanagement.infrastructure.messaging.rabbitmq;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The projections of IAM users and Billing subscriptions (T10b) on a real RabbitMQ and PostgreSQL (docs/schema.sql).
 * Messages are published as raw JSON, exactly as rumi-iam-service and rumi-billing-service do.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:docs/schema.sql",
        "spring.jpa.hibernate.ddl-auto=validate",
        "rumi.messaging.enabled=false",
        "rumi.outbox.relay.enabled=false",
        "spring.rabbitmq.listener.simple.retry.initial-interval=100ms"
})
class PlatformDirectorySubscriberIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("buildingsdb").withUsername("rumi").withPassword("rumi");
    static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:3.13-management");
    private static final UUID USER_ID = UUID.fromString("c1d2e3f4-a5b6-4c7d-8e9f-0a1b2c3d4e5f");
    private static final UUID BUILDING_ID = UUID.fromString("7a9b3c1d-2e4f-4b6a-8c0d-1e2f3a4b5c6d");
    private static final Instant T0 = Instant.parse("2026-11-29T06:00:00Z");

    static {
        POSTGRES.start();
        RABBIT.start();
    }

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.rabbitmq.host", RABBIT::getHost);
        registry.add("spring.rabbitmq.port", RABBIT::getAmqpPort);
        registry.add("spring.rabbitmq.username", RABBIT::getAdminUsername);
        registry.add("spring.rabbitmq.password", RABBIT::getAdminPassword);
    }

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void startClean() {
        jdbcTemplate.update("DELETE FROM processed_events");
        jdbcTemplate.update("DELETE FROM user_directory");
        jdbcTemplate.update("DELETE FROM building_subscriptions");
        for (String dlq : List.of(PlatformDirectoryMessagingConfiguration.USER_PROFILE_CHANGED_DLQ,
                PlatformDirectoryMessagingConfiguration.SUBSCRIPTION_CHANGED_DLQ)) {
            while (rabbitTemplate.receive(dlq) != null) {
                // drain the dead letters of earlier tests
            }
        }
    }

    @Test
    void keepsTheNameAndStatusOfAUserAndAnOlderEventDoesNotOverwriteThem() {
        UUID first = UUID.randomUUID();
        UUID late = UUID.randomUUID();
        publishUser(userProfile(first, "Ana Torres", "ACTIVE", T0.plusSeconds(60)));
        awaitUntil(() -> processed(first));

        publishUser(userProfile(late, "Ana T.", "SUSPENDED", T0));

        awaitUntil(() -> processed(late));
        assertThat(users()).containsExactly("Ana Torres ACTIVE");
    }

    @Test
    void theSameUserEventDeliveredTwiceIsAppliedOnce() {
        UUID eventId = UUID.randomUUID();
        String event = userProfile(eventId, "Ana Torres", "ACTIVE", T0);

        publishUser(event);
        publishUser(event);

        awaitUntil(() -> processed(eventId));
        sleep(Duration.ofSeconds(1));
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM processed_events", Integer.class)).isEqualTo(1);
        assertThat(users()).containsExactly("Ana Torres ACTIVE");
        assertThat(rabbitTemplate.receive(PlatformDirectoryMessagingConfiguration.USER_PROFILE_CHANGED_DLQ)).isNull();
    }

    @Test
    void keepsTheLatestSubscriptionOfTheBuilding() {
        UUID chosen = UUID.randomUUID();
        UUID paid = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        publishSubscription(subscription(chosen, subscriptionId, "PENDING_PAYMENT", null, T0));
        awaitUntil(() -> processed(chosen));

        publishSubscription(subscription(paid, subscriptionId, "ACTIVE", T0.plus(Duration.ofDays(30)),
                T0.plusSeconds(120)));

        awaitUntil(() -> processed(paid));
        assertThat(jdbcTemplate.queryForList(
                "SELECT plan_code || ' ' || status || ' ' || to_char(expires_at, 'YYYY-MM-DD')"
                        + " FROM building_subscriptions WHERE building_id = ?", String.class, BUILDING_ID))
                .containsExactly("MONTHLY ACTIVE 2026-12-29");
    }

    @Test
    void anIncompleteOrMalformedMessageGoesToTheDeadLetterQueue() {
        publishUser("{\"eventId\":\"" + UUID.randomUUID() + "\",\"userId\":\"" + USER_ID + "\",\"occurredAt\":\""
                + T0 + "\"}");
        publishSubscription("{\"eventId\":\"not-a-uuid\"}");

        assertThat(rabbitTemplate.receive(PlatformDirectoryMessagingConfiguration.USER_PROFILE_CHANGED_DLQ, 10_000))
                .isNotNull();
        assertThat(rabbitTemplate.receive(PlatformDirectoryMessagingConfiguration.SUBSCRIPTION_CHANGED_DLQ, 10_000))
                .isNotNull();
        assertThat(users()).isEmpty();
    }

    private static String userProfile(UUID eventId, String fullName, String status, Instant occurredAt) {
        return "{\"eventId\":\"" + eventId + "\",\"userId\":\"" + USER_ID + "\",\"fullName\":\"" + fullName
                + "\",\"role\":\"ADMINISTRATOR\",\"status\":\"" + status + "\",\"occurredAt\":\"" + occurredAt + "\"}";
    }

    private static String subscription(UUID eventId, UUID subscriptionId, String status, Instant expiresAt,
                                       Instant occurredAt) {
        String expiry = expiresAt == null ? "null" : "\"" + expiresAt + "\"";
        String start = expiresAt == null ? "null" : "\"" + occurredAt + "\"";
        return "{\"eventId\":\"" + eventId + "\",\"subscriptionId\":\"" + subscriptionId + "\",\"buildingId\":\""
                + BUILDING_ID + "\",\"ownerId\":\"" + USER_ID + "\",\"planCode\":\"MONTHLY\",\"status\":\"" + status
                + "\",\"startsAt\":" + start + ",\"expiresAt\":" + expiry + ",\"occurredAt\":\"" + occurredAt + "\"}";
    }

    private void publishUser(String json) {
        publish(PlatformDirectoryMessagingConfiguration.IAM_EXCHANGE,
                PlatformDirectoryMessagingConfiguration.USER_PROFILE_CHANGED_ROUTING_KEY, json);
    }

    private void publishSubscription(String json) {
        publish(PlatformDirectoryMessagingConfiguration.BILLING_EXCHANGE,
                PlatformDirectoryMessagingConfiguration.SUBSCRIPTION_CHANGED_ROUTING_KEY, json);
    }

    private void publish(String exchange, String routingKey, String json) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        rabbitTemplate.send(exchange, routingKey, new Message(json.getBytes(StandardCharsets.UTF_8), properties));
    }

    private List<String> users() {
        return jdbcTemplate.queryForList("SELECT full_name || ' ' || status FROM user_directory", String.class);
    }

    private boolean processed(UUID eventId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM processed_events WHERE event_id = ?", Integer.class, eventId);
        return count != null && count == 1;
    }

    private static void awaitUntil(BooleanSupplier condition) {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Condition not met within 10 seconds");
            }
            sleep(Duration.ofMillis(100));
        }
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
