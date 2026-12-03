package com.zsim.core.components;

import com.zsim.core.survival.SurvivalConfig;

public final class NeedsComponent implements Component {

    private double hunger;
    private double thirst;
    private double fatigue;

    public NeedsComponent(
            double hunger,
            double thirst,
            double fatigue
    ) {

        this.hunger = clamp(hunger);
        this.thirst = clamp(thirst);
        this.fatigue = clamp(fatigue);
    }

    public void update(double seconds) {
        update(seconds, 1.0);
    }

    public void update(
            double seconds,
            double fatigueMultiplier
    ) {

        validateAmount(seconds);
        validateAmount(fatigueMultiplier);

        double minutes = seconds / 60.0;

        hunger = clamp(
                hunger
                        + minutes
                        * SurvivalConfig.HUNGER_RATE
        );

        thirst = clamp(
                thirst
                        + minutes
                        * SurvivalConfig.THIRST_RATE
        );

        fatigue = clamp(
                fatigue
                        + minutes
                        * SurvivalConfig.FATIGUE_RATE
                        * fatigueMultiplier
        );
    }

    public void satisfyHunger(double amount) {

        validateAmount(amount);

        hunger = clamp(hunger - amount);
    }

    public void satisfyThirst(double amount) {

        validateAmount(amount);

        thirst = clamp(thirst - amount);
    }

    public void recoverFatigue(double amount) {

        validateAmount(amount);

        fatigue = clamp(fatigue - amount);
    }

    public double getHunger() {
        return hunger;
    }

    public double getThirst() {
        return thirst;
    }

    public double getFatigue() {
        return fatigue;
    }

    public boolean isStarving() {
        return hunger >= 100;
    }

    public boolean isDehydrated() {
        return thirst >= 100;
    }

    public boolean isExhausted() {
        return fatigue >= 100;
    }

    private double clamp(double value) {

        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(
                    "Need value must be finite."
            );
        }

        return Math.max(0, Math.min(100, value));
    }

    private void validateAmount(double amount) {

        if (!Double.isFinite(amount) || amount < 0) {

            throw new IllegalArgumentException(
                    "Invalid need adjustment."
            );
        }
    }
}
