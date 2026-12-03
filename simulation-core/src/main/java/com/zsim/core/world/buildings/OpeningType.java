package com.zsim.core.world.buildings;

public enum OpeningType {

    DOOR(100),
    WINDOW(40),
    GARAGE_DOOR(180);

    private final double maximumIntegrity;

    OpeningType(double maximumIntegrity) {

        this.maximumIntegrity = maximumIntegrity;
    }

    public double getMaximumIntegrity() {

        return maximumIntegrity;
    }

    public boolean isDoor() {

        return this != WINDOW;
    }
}
