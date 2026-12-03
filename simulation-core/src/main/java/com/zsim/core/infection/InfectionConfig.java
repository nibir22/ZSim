package com.zsim.core.infection;

public final class InfectionConfig {

    private InfectionConfig() {
    }

    public static final int INITIAL_INFECTED = 1;

    // Delay after the simulation begins.
    public static final long OUTBREAK_DELAY = 6 * 3600L;

    public static final long MIN_INCUBATION = 6 * 3600L;
    public static final long MAX_INCUBATION = 12 * 3600L;

    public static final long MIN_SYMPTOMATIC_DURATION =
            2 * 3600L;

    public static final long MAX_SYMPTOMATIC_DURATION =
            4 * 3600L;

    public static final double DAMAGE_PER_MINUTE = 0.15;
}
