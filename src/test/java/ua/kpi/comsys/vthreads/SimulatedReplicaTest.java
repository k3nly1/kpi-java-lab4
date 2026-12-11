package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SimulatedReplicaTest {

    @ParameterizedTest
    @EnumSource(MetricType.class)
    void generatesValueWithinRange(MetricType type) throws InterruptedException {
        SensorQuery query = new SensorQuery("DEV-SENSOR99", type.name());

        SensorPing ping = new SimulatedReplica("Replica-A").ping(query);

        assertEquals("Replica-A", ping.replicaNode());
        assertTrue(ping.metricValue() >= type.min() && ping.metricValue() <= type.max());
    }
}
