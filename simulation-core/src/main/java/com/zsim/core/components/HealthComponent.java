package com.zsim.core.components;

public final class HealthComponent implements Component {

    private double health = 100;
    private boolean infected = false;

    public double getHealth() {
        return health;
    }

    public void damage(double amount) {
        if (!Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException("Invalid damage.");
        }

        health = Math.max(0, health - amount);
    }

    public boolean isAlive() {
        return health > 0;
    }

    public boolean isInfected() {
        return infected;
    }

    public void setInfected(boolean infected) {
        this.infected = infected;
    }
}
