package com.zsim.core.components;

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
        hunger = clamp(hunger + seconds * 0.001);
        thirst = clamp(thirst + seconds * 0.002);
        fatigue = clamp(fatigue + seconds * 0.001);
    }

    private double clamp(double value) {
        return Math.max(0, Math.min(100, value));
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
}
