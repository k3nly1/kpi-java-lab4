package ua.kpi.comsys.vthreads;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class SimulatedReplica implements Replica {

    private static final long MIN_DELAY_MS = 100;
    private static final long MAX_DELAY_MS = 600;

    private final String node;

    public SimulatedReplica(String node) {
        this.node = node;
    }

    public static List<Replica> defaultReplicas() {
        return List.of(
                new SimulatedReplica("Replica-A"),
                new SimulatedReplica("Replica-B"),
                new SimulatedReplica("Replica-C"));
    }

    @Override
    public SensorPing ping(SensorQuery query) throws InterruptedException {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Thread.sleep(random.nextLong(MIN_DELAY_MS, MAX_DELAY_MS + 1));
        MetricType type = MetricType.valueOf(query.metricType());
        double value = random.nextDouble(type.min(), type.max());
        return new SensorPing(query.deviceId(), node, value, Instant.now());
    }
}
