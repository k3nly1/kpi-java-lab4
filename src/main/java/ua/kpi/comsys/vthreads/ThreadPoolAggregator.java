package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class ThreadPoolAggregator extends InvokeAnyAggregator {

    public ThreadPoolAggregator(List<Replica> replicas, int poolSize) {
        super(replicas, new ThreadPoolExecutor(
                poolSize, poolSize, 0, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>()));
    }
}
