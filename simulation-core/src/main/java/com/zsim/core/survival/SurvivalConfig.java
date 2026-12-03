package com.zsim.core.survival;

public final class SurvivalConfig {

    private SurvivalConfig() {
    }

    // Need accumulation per simulated minute.
    public static final double HUNGER_RATE = 0.025;
    public static final double THIRST_RATE = 0.055;
    public static final double FATIGUE_RATE = 0.06;

    // Activity modifiers.
    public static final double TRAVEL_FATIGUE_MULTIPLIER = 1.5;
    public static final double WORK_FATIGUE_MULTIPLIER = 1.15;

    // Need satisfaction thresholds.
    public static final double EAT_THRESHOLD = 60;
    public static final double DRINK_THRESHOLD = 60;

    // Recovery per consumed resource unit.
    public static final double FOOD_RECOVERY = 40;
    public static final double WATER_RECOVERY = 35;

    // Fatigue recovery per minute of sleep.
    public static final double SLEEP_RECOVERY = 0.15;

    // Health damage per minute at critical need levels.
    public static final double STARVATION_DAMAGE = 0.025;
    public static final double DEHYDRATION_DAMAGE = 0.08;
    public static final double EXHAUSTION_DAMAGE = 0.01;

    // Initial personal supplies.
    public static final int STARTING_FOOD = 2;
    public static final int STARTING_WATER = 3;
}
