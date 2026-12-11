package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;

abstract class InvokeAnyAggregator extends AbstractTelemetryAggregator {

    InvokeAnyAggregator(List<Replica> replicas, ExecutorService executor) {
        super(replicas, executor);
    }

    @Override
    protected SensorPing fetchFirst(List<Callable<SensorPing>> calls) {
        try {
            return executor.invokeAny(calls);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Request interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("All replicas failed", e);
        }
    }
}
