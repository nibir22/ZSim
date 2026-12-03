package com.zsim.core.zombie;

public final class ZombieConfig {

    private ZombieConfig() {
    }

    public static final long MIN_REANIMATION_DELAY = 120;
    public static final long MAX_REANIMATION_DELAY = 600;

    public static final double MIN_SPEED = 0.45;
    public static final double MAX_SPEED = 0.85;

    public static final double DETECTION_RADIUS = 25.0;
    public static final double HUMAN_DETECTION_RADIUS = 35.0;

    public static final double ATTACK_RANGE = 1.5;
    public static final long ATTACK_COOLDOWN = 30;

    public static final double ATTACK_DAMAGE = 5.0;
    public static final double INFECTION_PROBABILITY = 0.80;

    public static final long BEHAVIOR_INTERVAL = 5;

    public static final double FLEE_DISTANCE = 60.0;

    public static final long MIN_IDLE_DURATION = 30;
    public static final long MAX_IDLE_DURATION = 180;
}
