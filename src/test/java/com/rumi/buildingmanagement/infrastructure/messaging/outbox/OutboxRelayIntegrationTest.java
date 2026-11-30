package com.rumi.buildingmanagement.infrastructure.messaging.outbox;

import com.rumi.buildingmanagement.BuildingFixtures;
import com.rumi.buildingmanagement.MutableClock;
import com.rumi.buildingmanagement.application.BuildingApplicationService;
import com.rumi.buildingmanagement.domain.model.Building;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.net.ConnectException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the outbox against a real PostgreSQL with the tables of docs/schema.sql (Hibernate only validates them),
 * because FOR UPDATE SKIP LOCKED and jsonb are PostgreSQL behavior. The publisher is a stand-in whose broker can be
 * switched off; RabbitOutboxPublisherTest covers the real RabbitMQ publisher.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:docs/schema.sql",
        "spring.jpa.hibernate.ddl-auto=validate",
        "rumi.messaging.enabled=false",
        "rumi.outbox.relay.enabled=false",
        "rumi.outbox.relay.batch-size=5",
        "rumi.outbox.relay.max-attempts=3",
        "rumi.outbox.relay.initial-backoff=PT10S",
        "rumi.outbox.relay.max-backoff=PT15S",
        "rumi.outbox.cleanup.retention=P7D"
})
class OutboxRelayIntegrationTest {

    private static final Instant START = Instant.parse("2026-11-28T06:00:00Z");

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

    @TestConfiguration
    static class StandIns {

        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(START);
        }

        @Bean
        @Primary
        SwitchableBroker switchableBroker() {
            return new SwitchableBroker();
        }
    }

    @Autowired
    private BuildingApplicationService buildingService;

    @Autowired
    private OutboxRelay relay;

    @Autowired
    private OutboxCleanup cleanup;

    @Autowired
    private SpringDataOutboxEventRepository outboxEvents;

    @Autowired
    private SwitchableBroker broker;

    @Autowired
    private MutableClock clock;

    @BeforeEach
    void resetState() {
        outboxEvents.deleteAll();
        broker.reset();
        clock.set(START);
    }

    @Test
    void anEventStaysInTheOutboxWhileTheBrokerIsDownAndIsPublishedWhenItComesBack() {
        broker.down();
        Building building = buildingService.registerBuilding(BuildingFixtures.pendingBuilding());

        assertThat(relay.relayBatch()).isZero();
        OutboxEventJpaEntity pending = onlyEvent();
        assertThat(pending.getAggregateId()).isEqualTo(building.getId());
        assertThat(pending.getPublishedAt()).isNull();
        assertThat(pending.getAttempts()).isEqualTo(1);
        assertThat(pending.getLastError()).contains("Connection refused");
        assertThat(pending.getNextAttemptAt()).isEqualTo(START.plusSeconds(10));

        // Not due yet: the backoff is respected even if the broker is back.
        broker.up();
        assertThat(relay.relayBatch()).isZero();

        clock.advance(Duration.ofSeconds(10));
        assertThat(relay.relayBatch()).isEqualTo(1);
        OutboxEventJpaEntity published = onlyEvent();
        assertThat(published.getPublishedAt()).isEqualTo(START.plusSeconds(10));
        assertThat(published.getLastError()).isNull();
        assertThat(broker.published()).containsExactly(published.getEventId());

        assertThat(relay.relayBatch()).isZero();
        assertThat(broker.published()).hasSize(1);
    }

    @Test
    void anEventThatKeepsFailingIsMarkedAsFailedAfterTheMaximumAttempts() {
        broker.down();
        buildingService.registerBuilding(BuildingFixtures.pendingBuilding());

        relay.relayBatch();
        assertThat(onlyEvent().getNextAttemptAt()).isEqualTo(START.plusSeconds(10));
        clock.advance(Duration.ofSeconds(10));
        relay.relayBatch();
        // The backoff doubles (20 s) but never exceeds max-backoff (15 s).
        assertThat(onlyEvent().getNextAttemptAt()).isEqualTo(START.plusSeconds(10 + 15));
        clock.advance(Duration.ofSeconds(15));
        relay.relayBatch();

        OutboxEventJpaEntity failed = onlyEvent();
        assertThat(failed.getAttempts()).isEqualTo(3);
        assertThat(failed.getFailedAt()).isEqualTo(START.plusSeconds(25));
        assertThat(failed.getPublishedAt()).isNull();

        broker.up();
        clock.advance(Duration.ofHours(1));
        assertThat(relay.relayBatch()).isZero();
        assertThat(broker.published()).isEmpty();
    }

    @Test
    void twoRelaysRunningAtTheSameTimeNeverPublishTheSameEvent() throws Exception {
        IntStream.range(0, 10).forEach(i -> buildingService.registerBuilding(
                Building.register(UUID.randomUUID(), BuildingFixtures.profile(), BuildingFixtures.ADMINISTRATOR_ID)));
        // Each relay holds its locked batch until the other one is publishing too.
        broker.holdUntilRelaysPublishConcurrently(2);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(relay::relayBatch);
            Future<Integer> second = executor.submit(relay::relayBatch);
            int total = first.get(30, TimeUnit.SECONDS) + second.get(30, TimeUnit.SECONDS);

            assertThat(broker.relaysOverlapped()).as("both relays held a batch at the same time").isTrue();
            assertThat(total).isEqualTo(10);
        } finally {
            executor.shutdownNow();
        }

        assertThat(broker.published()).hasSize(10).doesNotHaveDuplicates();
        assertThat(broker.publishedByThread().values()).containsExactlyInAnyOrder(5, 5);
        assertThat(outboxEvents.findAll()).allSatisfy(event -> assertThat(event.getPublishedAt()).isNotNull());
    }

    @Test
    void theCleanupDeletesOnlyTheEventsPublishedLongerAgoThanTheRetention() {
        buildingService.registerBuilding(BuildingFixtures.pendingBuilding());
        relay.relayBatch();
        clock.advance(Duration.ofDays(8));
        Building recent = buildingService.registerBuilding(BuildingFixtures.pendingBuilding());
        relay.relayBatch();

        assertThat(cleanup.deletePublishedEvents()).isEqualTo(1);

        assertThat(outboxEvents.findAll()).singleElement()
                .satisfies(event -> assertThat(event.getAggregateId()).isEqualTo(recent.getId()));
    }

    private OutboxEventJpaEntity onlyEvent() {
        List<OutboxEventJpaEntity> events = outboxEvents.findAll();
        assertThat(events).hasSize(1);
        return events.getFirst();
    }

    /**
     * Stand-in for RabbitMQ: records what it receives, can be switched off, and can make two relays wait for each
     * other while each holds its locked batch.
     */
    static class SwitchableBroker implements OutboxPublisher {

        private final List<UUID> published = new CopyOnWriteArrayList<>();
        private final Map<String, Integer> publishedByThread = new ConcurrentHashMap<>();
        private final AtomicBoolean available = new AtomicBoolean(true);
        private final AtomicBoolean overlapped = new AtomicBoolean(false);
        private volatile CountDownLatch relaysInside;

        @Override
        public void publish(OutboxMessage message) {
            if (!available.get()) {
                throw new AmqpConnectException(new ConnectException("Connection refused"));
            }
            CountDownLatch latch = relaysInside;
            String thread = Thread.currentThread().getName();
            if (latch != null && !publishedByThread.containsKey(thread)) {
                latch.countDown();
                try {
                    overlapped.compareAndSet(false, latch.await(10, TimeUnit.SECONDS));
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            publishedByThread.merge(thread, 1, Integer::sum);
            published.add(message.eventId());
        }

        void down() {
            available.set(false);
        }

        void up() {
            available.set(true);
        }

        void holdUntilRelaysPublishConcurrently(int relays) {
            relaysInside = new CountDownLatch(relays);
        }

        void reset() {
            published.clear();
            publishedByThread.clear();
            available.set(true);
            overlapped.set(false);
            relaysInside = null;
        }

        List<UUID> published() {
            return published;
        }

        Map<String, Integer> publishedByThread() {
            return publishedByThread;
        }

        boolean relaysOverlapped() {
            return overlapped.get();
        }
    }
}
