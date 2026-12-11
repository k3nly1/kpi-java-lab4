package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.Executors;

public class VirtualThreadAggregator extends InvokeAnyAggregator {

    public VirtualThreadAggregator(List<Replica> replicas) {
        super(replicas, Executors.newVirtualThreadPerTaskExecutor());
    }
}
