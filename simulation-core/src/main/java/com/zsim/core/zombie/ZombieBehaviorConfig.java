package com.zsim.core.zombie;

public final class ZombieBehaviorConfig {

    private ZombieBehaviorConfig() {
    }

    public static final long MEMORY_DURATION = 180;

    public static final long SEARCH_DURATION = 90;

    public static final double SEARCH_RADIUS = 30;

    public static final long SEARCH_RETRY_INTERVAL = 5;

    public static final int MAX_SEARCH_ATTEMPTS = 6;

    public static final double WANDER_MIN_DISTANCE = 15;

    public static final double WANDER_MAX_DISTANCE = 80;

    public static final long MIN_DORMANT_DURATION = 30;

    public static final long MAX_DORMANT_DURATION = 180;

    public static final double WANDER_PROBABILITY = 0.65;

    public static final long WALKER_REPLAN_INTERVAL = 5;

    public static final long ALPHA_REPLAN_INTERVAL = 2;

    public static final double ARRIVAL_DISTANCE = 1.5;
}
