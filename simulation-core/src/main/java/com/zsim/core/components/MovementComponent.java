package com.zsim.core.components;

import java.util.Random;

public final class MovementComponent implements Component {

    private final double speed;
    private final Random random;

    private double destinationX;
    private double destinationY;

    private boolean hasDestination;

    public MovementComponent(double speed, long seed) {

        if (!Double.isFinite(speed) || speed <= 0) {
            throw new IllegalArgumentException(
                    "Invalid movement speed."
            );
        }

        this.speed = speed;
        this.random = new Random(seed);
    }

    public void setDestination(double x, double y) {
        destinationX = x;
        destinationY = y;
        hasDestination = true;
    }

    public void clearDestination() {
        hasDestination = false;
    }

    public boolean hasDestination() {
        return hasDestination;
    }

    public double getDestinationX() {
        return destinationX;
    }

    public double getDestinationY() {
        return destinationY;
    }

    public double getSpeed() {
        return speed;
    }

    public Random getRandom() {
        return random;
    }
}
