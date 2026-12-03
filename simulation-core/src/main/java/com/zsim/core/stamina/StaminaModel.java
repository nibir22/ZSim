package com.zsim.core.stamina;

import com.zsim.core.combat.WeaponType;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.skills.SkillType;

public final class StaminaModel {

    private StaminaModel() {
    }

    public static boolean appliesTo(Entity entity) {

        return entity.hasComponent(HumanComponent.class)
                && !entity.hasComponent(ZombieComponent.class)
                && entity.getComponent(HealthComponent.class)
                        .map(HealthComponent::isAlive)
                        .orElse(false);
    }

    public static StaminaComponent getOrCreate(Entity entity) {

        if (!appliesTo(entity)) {

            throw new IllegalArgumentException(
                    "Stamina only applies to living humans."
            );
        }

        return entity.getComponent(StaminaComponent.class)
                .orElseGet(() -> {

                    var stamina = new StaminaComponent();

                    entity.addComponent(stamina);

                    return stamina;
                });
    }

    public static double fraction(Entity entity) {

        if (!appliesTo(entity)) {
            return 1;
        }

        return getOrCreate(entity).getFraction();
    }

    public static double endurance(Entity entity) {

        double fitness = entity
                .getComponent(SkillComponent.class)
                .map(skills ->
                        skills.getLevel(SkillType.FITNESS))
                .orElse(50.0) / 100.0;

        int age = entity
                .getComponent(HumanComponent.class)
                .map(HumanComponent::age)
                .orElse(30);

        double ageFactor;

        if (age < 6) {
            ageFactor = 0.45;
        } else if (age < 13) {
            ageFactor = 0.75;
        } else if (age < 18) {
            ageFactor = 0.90;
        } else if (age < 55) {
            ageFactor = 1.0;
        } else if (age < 70) {
            ageFactor = 0.8;
        } else {
            ageFactor = 0.6;
        }

        double traitFactor = entity
                .getComponent(TraitComponent.class)
                .map(traits -> {

                    double factor = 1.0;

                    if (traits.hasTrait("athletic")) {
                        factor *= 1.20;
                    }

                    if (traits.hasTrait("low_endurance")) {
                        factor *= 0.75;
                    }

                    return factor;
                })
                .orElse(1.0);

        return Math.max(
                0.25,
                (0.65 + fitness * 0.9)
                        * ageFactor
                        * traitFactor
        );
    }

    public static double physicalCondition(Entity entity) {

        double health = entity
                .getComponent(HealthComponent.class)
                .map(HealthComponent::getHealth)
                .orElse(100.0) / 100.0;

        NeedsComponent needs = entity
                .getComponent(NeedsComponent.class)
                .orElse(null);

        double fatigue = needs == null
                ? 0 : needs.getFatigue() / 100.0;

        double hunger = needs == null
                ? 0 : needs.getHunger() / 100.0;

        double thirst = needs == null
                ? 0 : needs.getThirst() / 100.0;

        return Math.max(
                0.25,
                1.0
                - (1 - health) * 0.35
                - fatigue * 0.25
                - hunger * 0.10
                - thirst * 0.20
        );
    }

    public static double movementMultiplier(
            Entity entity,
            boolean fleeing
    ) {

        if (!appliesTo(entity)) {
            return 1.0;
        }

        StaminaComponent stamina = getOrCreate(entity);

        double remaining = stamina.getStamina();

        double multiplier;

        if (stamina.isExhausted()) {

            multiplier =
                    StaminaConfig.EXHAUSTED_MULTIPLIER
                    + remaining / 40.0 * 0.30;

        } else if (!fleeing) {

            multiplier = 1.0;

        } else if (remaining >= 60) {

            multiplier =
                    StaminaConfig.SPRINT_MULTIPLIER;

        } else if (remaining >= 30) {

            multiplier =
                    1.15 + (remaining - 30) / 30.0 * 0.35;

        } else {

            multiplier =
                    0.95 + (remaining - 10) / 20.0 * 0.20;
        }

        return multiplier * physicalCondition(entity);
    }

    public static void updateMovement(
            Entity entity,
            double movingSeconds,
            double totalSeconds,
            boolean fleeing
    ) {

        if (!appliesTo(entity) || totalSeconds <= 0) {
            return;
        }

        StaminaComponent stamina = getOrCreate(entity);
        if (stamina.getStamina() == StaminaConfig.MAX_STAMINA
                && movingSeconds == 0 && Double.isFinite(totalSeconds)) {
            return;
        }

        ActivityType activity = entity
                .getComponent(ActivityComponent.class)
                .map(ActivityComponent::getCurrentActivity)
                .orElse(ActivityType.IDLE);

        double condition = physicalCondition(entity);
        double endurance = endurance(entity);

        movingSeconds = Math.max(
                0,
                Math.min(movingSeconds, totalSeconds)
        );

        double stationarySeconds =
                totalSeconds - movingSeconds;

        if (movingSeconds > 0) {

            if (fleeing && stamina.canSprint()) {

                stamina.consume(
                        StaminaConfig.SPRINT_DRAIN_PER_SECOND
                                * movingSeconds
                                / endurance
                                / condition
                );

            } else {

                stamina.recover(
                        StaminaConfig.WALK_RECOVERY_PER_SECOND
                                * movingSeconds
                                * endurance
                                * condition
                );
            }
        }

        if (stationarySeconds <= 0) {
            return;
        }

        // Combat is physically demanding. Do not recover
        // stamina merely because the fighter is stationary.
        if (activity == ActivityType.FIGHTING
                || activity == ActivityType.BARRICADING) {

            return;
        }

        double recoveryRate =
                activity == ActivityType.SLEEPING
                        ? StaminaConfig.SLEEP_RECOVERY_PER_SECOND
                        : StaminaConfig.REST_RECOVERY_PER_SECOND;

        stamina.recover(
                recoveryRate
                        * stationarySeconds
                        * endurance
                        * condition
        );
    }

    public static boolean canAttack(
            Entity entity,
            WeaponType weapon
    ) {

        if (!appliesTo(entity)) {
            return false;
        }

        double required = Math.max(
                StaminaConfig.MINIMUM_ATTACK_STAMINA,
                attackCost(entity, weapon)
        );

        return getOrCreate(entity).getStamina()
                >= required;
    }

    public static double attackCost(
            Entity entity,
            WeaponType weapon
    ) {

        double baseCost = switch (weapon) {

            case UNARMED ->
                    StaminaConfig.UNARMED_ATTACK_COST;

            case MELEE ->
                    StaminaConfig.MELEE_ATTACK_COST;

            case FIREARM ->
                    StaminaConfig.FIREARM_ATTACK_COST;
        };

        return baseCost
                / endurance(entity)
                / physicalCondition(entity);
    }

    public static void consumeAttack(
            Entity entity,
            WeaponType weapon
    ) {

        if (!appliesTo(entity)) {
            return;
        }

        getOrCreate(entity).consume(
                attackCost(entity, weapon)
        );
    }

    public static double combatMultiplier(Entity entity) {

        return 0.35 + fraction(entity) * 0.65;
    }
}
