package ua.kpi.comsys.vthreads;

enum MetricType {
    TEMPERATURE(-40, 85),
    HUMIDITY(0, 100),
    PRESSURE(900, 1100),
    VOLTAGE(3.0, 24.0);

    private final double min;
    private final double max;

    MetricType(double min, double max) {
        this.min = min;
        this.max = max;
    }

    double min() {
        return min;
    }

    double max() {
        return max;
    }
}
