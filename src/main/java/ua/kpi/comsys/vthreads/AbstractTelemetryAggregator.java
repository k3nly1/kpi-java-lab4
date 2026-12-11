package ua.kpi.comsys.vthreads;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.regex.Pattern;

public abstract class AbstractTelemetryAggregator implements NetworkTelemetryAggregator, AutoCloseable {

    private static final Pattern DEVICE_ID = Pattern.compile("DEV-[A-Z0-9]{4,8}");

    private final List<Replica> replicas;
    protected final ExecutorService executor;

    protected AbstractTelemetryAggregator(List<Replica> replicas, ExecutorService executor) {
        this.replicas = List.copyOf(replicas);
        this.executor = executor;
    }

    @Override
    public TelemetryReport fetchFastestMetric(SensorQuery query) {
        validate(query);
        long start = System.nanoTime();
        List<Callable<SensorPing>> calls = replicas.stream()
                .<Callable<SensorPing>>map(replica -> () -> replica.ping(query))
                .toList();
        SensorPing fastest = fetchFirst(calls);
        long latencyMs = (System.nanoTime() - start) / 1_000_000;
        return new TelemetryReport("TRACE-IOT-" + UUID.randomUUID(), query, fastest, latencyMs);
    }

    protected abstract SensorPing fetchFirst(List<Callable<SensorPing>> calls);

    @Override
    public void close() {
        executor.close();
    }

    private static void validate(SensorQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("Query cannot be null");
        }
        if (query.deviceId() == null || !DEVICE_ID.matcher(query.deviceId()).matches()) {
            throw new IllegalArgumentException("Invalid deviceId: " + query.deviceId());
        }
        boolean knownType = Arrays.stream(MetricType.values())
                .anyMatch(type -> type.name().equals(query.metricType()));
        if (!knownType) {
            throw new IllegalArgumentException("Invalid metricType: " + query.metricType());
        }
    }
}
