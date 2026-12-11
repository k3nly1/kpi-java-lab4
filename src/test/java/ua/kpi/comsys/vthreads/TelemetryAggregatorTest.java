package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@Timeout(5)
class TelemetryAggregatorTest {

    private static final SensorQuery QUERY = new SensorQuery("DEV-IOT01", "TEMPERATURE");

    static Stream<Named<Function<List<Replica>, AbstractTelemetryAggregator>>> aggregators() {
        return Stream.of(
                Named.of("ThreadPool", replicas -> new ThreadPoolAggregator(replicas, 10)),
                Named.of("CompletableFuture", replicas -> new CompletableFutureAggregator(replicas, 10)),
                Named.of("VirtualThreads", VirtualThreadAggregator::new));
    }

    @ParameterizedTest
    @MethodSource("aggregators")
    void buildsReportFromSimulatedReplicas(Function<List<Replica>, AbstractTelemetryAggregator> factory) {
        try (var aggregator = factory.apply(SimulatedReplica.defaultReplicas())) {
            TelemetryReport report = aggregator.fetchFastestMetric(QUERY);

            assertTrue(report.traceId().startsWith("TRACE-IOT-"));
            assertEquals(QUERY, report.query());
            assertEquals("DEV-IOT01", report.fastestPing().deviceId());
            assertTrue(report.totalLatencyMs() >= 100);
        }
    }

    @ParameterizedTest
    @MethodSource("aggregators")
    void returnsFastestPingAndCancelsOthers(Function<List<Replica>, AbstractTelemetryAggregator> factory)
            throws InterruptedException {
        CountDownLatch started = new CountDownLatch(2);
        CountDownLatch cancelled = new CountDownLatch(2);
        Replica slow = query -> {
            started.countDown();
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException e) {
                cancelled.countDown();
                throw e;
            }
            return ping("slow");
        };
        Replica fast = query -> {
            started.await();
            return ping("fast");
        };

        try (var aggregator = factory.apply(List.of(slow, fast, slow))) {
            assertEquals("fast", aggregator.fetchFastestMetric(QUERY).fastestPing().replicaNode());
            assertTrue(cancelled.await(2, TimeUnit.SECONDS));
        }
    }

    @ParameterizedTest
    @MethodSource("aggregators")
    void ignoresFailedReplicas(Function<List<Replica>, AbstractTelemetryAggregator> factory) {
        Replica broken = query -> {
            throw new IllegalStateException("down");
        };
        Replica working = query -> ping("working");

        try (var aggregator = factory.apply(List.of(broken, working, broken))) {
            assertEquals("working", aggregator.fetchFastestMetric(QUERY).fastestPing().replicaNode());
        }
    }

    @ParameterizedTest
    @MethodSource("aggregators")
    void failsWhenAllReplicasFail(Function<List<Replica>, AbstractTelemetryAggregator> factory) {
        Replica broken = query -> {
            throw new IllegalStateException("down");
        };

        try (var aggregator = factory.apply(List.of(broken, broken, broken))) {
            assertThrows(IllegalStateException.class, () -> aggregator.fetchFastestMetric(QUERY));
        }
    }

    @ParameterizedTest
    @MethodSource("aggregators")
    void rejectsInvalidQueries(Function<List<Replica>, AbstractTelemetryAggregator> factory) {
        List<SensorQuery> invalid = List.of(
                new SensorQuery(null, "TEMPERATURE"),
                new SensorQuery("DEV-AB1", "TEMPERATURE"),
                new SensorQuery("DEV-ABCDEFGH1", "TEMPERATURE"),
                new SensorQuery("dev-iot01", "TEMPERATURE"),
                new SensorQuery("DEV-IOT01", null),
                new SensorQuery("DEV-IOT01", "SPEED"));

        try (var aggregator = factory.apply(SimulatedReplica.defaultReplicas())) {
            assertThrows(IllegalArgumentException.class, () -> aggregator.fetchFastestMetric(null));
            for (SensorQuery query : invalid) {
                assertThrows(IllegalArgumentException.class, () -> aggregator.fetchFastestMetric(query));
            }
        }
    }

    private static SensorPing ping(String node) {
        return new SensorPing("DEV-IOT01", node, 20, Instant.EPOCH);
    }
}
