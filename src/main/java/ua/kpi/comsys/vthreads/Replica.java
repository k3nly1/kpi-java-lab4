package ua.kpi.comsys.vthreads;

@FunctionalInterface
public interface Replica {

    SensorPing ping(SensorQuery query) throws InterruptedException;
}
