package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public class CompletableFutureAggregator extends AbstractTelemetryAggregator {

    public CompletableFutureAggregator(List<Replica> replicas, int poolSize) {
        super(replicas, Executors.newFixedThreadPool(poolSize));
    }

    @Override
    protected SensorPing fetchFirst(List<Callable<SensorPing>> calls) {
        try {
            return firstSuccessful(calls).join();
        } catch (CompletionException e) {
            throw new IllegalStateException("All replicas failed", e.getCause());
        }
    }

    private CompletableFuture<SensorPing> firstSuccessful(List<Callable<SensorPing>> calls) {
        CompletableFuture<SensorPing> winner = new CompletableFuture<>();
        AtomicInteger failures = new AtomicInteger();
        List<Future<?>> tasks = new ArrayList<>();
        Executor cancellable = task -> tasks.add(executor.submit(task));

        for (Callable<SensorPing> call : calls) {
            CompletableFuture.supplyAsync(asSupplier(call), cancellable)
                    .whenComplete((ping, error) -> {
                        if (error == null) {
                            winner.complete(ping);
                        } else if (failures.incrementAndGet() == calls.size()) {
                            winner.completeExceptionally(error);
                        }
                    });
        }
        return winner.whenComplete((ping, error) -> tasks.forEach(task -> task.cancel(true)));
    }

    private static Supplier<SensorPing> asSupplier(Callable<SensorPing> call) {
        return () -> {
            try {
                return call.call();
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        };
    }
}
