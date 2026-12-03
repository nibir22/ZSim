package com.zsim.core.infrastructure;

public final class InfrastructureConfig {

    private InfrastructureConfig() {
    }

    public static final long CELLULAR_FAILURE =
            86400L;

    public static final long ELECTRICITY_FAILURE =
            10 * 86400L;

    public static final long GENERATOR_RUNTIME_PER_LOAD = 4 * 3600L;
    public static final int GENERATOR_LOADS_BEFORE_SERVICE = 6;
    public static final double GENERATOR_SERVICE_SKILL = 40;

    public static final long WATER_FAILURE =
            12 * 86400L;
}
