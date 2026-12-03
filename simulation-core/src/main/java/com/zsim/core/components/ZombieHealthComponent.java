package com.zsim.core.components;

public final class ZombieHealthComponent
        implements Component {

    private final double maximumHealth;

    private double health;

    public ZombieHealthComponent() {
        this(100);
    }

    public ZombieHealthComponent(double maximumHealth) {

        if (!Double.isFinite(maximumHealth)
                || maximumHealth <= 0) {

            throw new IllegalArgumentException(
                    "Invalid maximum zombie health."
            );
        }

        this.maximumHealth = maximumHealth;
        this.health = maximumHealth;
    }

    public double getHealth() {
        return health;
    }

    public double getMaximumHealth() {
        return maximumHealth;
    }

    public void damage(double amount) {

        if (!Double.isFinite(amount) || amount < 0) {

            throw new IllegalArgumentException(
                    "Invalid damage amount."
            );
        }

        health = Math.max(0, health - amount);
    }

    public boolean isDestroyed() {
        return health <= 0;
    }
}
