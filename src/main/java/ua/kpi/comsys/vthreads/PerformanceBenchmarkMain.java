package ua.kpi.comsys.vthreads;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

public class PerformanceBenchmarkMain {

    private static final int WARM_UP_REQUESTS = 1_000;
    private static final int REQUESTS = 10_000;
    private static final int POOL_SIZE = 100;
    private static final SensorQuery QUERY = new SensorQuery("DEV-IOT01", "TEMPERATURE");

    public static void main(String[] args) throws InterruptedException, ExecutionException {
        List<Replica> replicas = SimulatedReplica.defaultReplicas();
        System.out.printf("%-20s %10s %10s %8s %8s %8s %8s %8s%n",
                "Approach", "Time, s", "ops/sec", "p50, ms", "p95, ms", "p99, ms", "Threads", "Heap, MB");
        benchmark("ThreadPool", () -> new ThreadPoolAggregator(replicas, POOL_SIZE));
        benchmark("CompletableFuture", () -> new CompletableFutureAggregator(replicas, POOL_SIZE));
        benchmark("VirtualThreads", () -> new VirtualThreadAggregator(replicas));
    }

    private static void benchmark(String name, Supplier<AbstractTelemetryAggregator> factory)
            throws InterruptedException, ExecutionException {
        System.gc();
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        try (AbstractTelemetryAggregator aggregator = factory.get()) {
            run(aggregator, WARM_UP_REQUESTS);
            threads.resetPeakThreadCount();

            AtomicLong peakHeap = new AtomicLong(usedHeapMb());
            long elapsed;
            long[] latencies;
            try (ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor()) {
                sampler.scheduleAtFixedRate(
                        () -> peakHeap.accumulateAndGet(usedHeapMb(), Math::max), 0, 50, TimeUnit.MILLISECONDS);
                long start = System.nanoTime();
                latencies = run(aggregator, REQUESTS);
                elapsed = System.nanoTime() - start;
                sampler.shutdownNow();
            }

            Arrays.sort(latencies);
            double seconds = elapsed / 1e9;
            System.out.printf(Locale.US, "%-20s %10.2f %10.0f %8d %8d %8d %8d %8d%n",
                    name, seconds, REQUESTS / seconds,
                    percentile(latencies, 50), percentile(latencies, 95), percentile(latencies, 99),
                    threads.getPeakThreadCount(), peakHeap.get());
        }
    }

    private static long[] run(NetworkTelemetryAggregator aggregator, int count)
            throws InterruptedException, ExecutionException {
        List<Future<Long>> futures = new ArrayList<>(count);
        try (ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < count; i++) {
                futures.add(clients.submit(() -> aggregator.fetchFastestMetric(QUERY).totalLatencyMs()));
            }
        }
        long[] latencies = new long[count];
        for (int i = 0; i < count; i++) {
            latencies[i] = futures.get(i).get();
        }
        return latencies;
    }

    private static long percentile(long[] sorted, int percent) {
        return sorted[(int) Math.ceil(percent / 100.0 * sorted.length) - 1];
    }

    private static long usedHeapMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
    }
}
