package com.zsim.core.stamina;

public final class StaminaConfig {

    private StaminaConfig() {
    }

    public static final double MAX_STAMINA = 100;

    public static final double SPRINT_DRAIN_PER_SECOND = 0.9;

    public static final double WALK_RECOVERY_PER_SECOND = 0.12;

    public static final double REST_RECOVERY_PER_SECOND = 0.45;

    public static final double SLEEP_RECOVERY_PER_SECOND = 0.8;

    public static final double EXHAUSTION_THRESHOLD = 10;

    public static final double SPRINT_RESUME_THRESHOLD = 40;

    public static final double SPRINT_MULTIPLIER = 1.5;

    public static final double EXHAUSTED_MULTIPLIER = 0.65;

    public static final double UNARMED_ATTACK_COST = 9;

    public static final double MELEE_ATTACK_COST = 7;

    public static final double FIREARM_ATTACK_COST = 2;

    public static final double MINIMUM_ATTACK_STAMINA = 3;
}
