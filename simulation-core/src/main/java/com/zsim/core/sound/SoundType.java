package com.zsim.core.sound;

public enum SoundType {

    FOOTSTEPS(12),
    RUNNING(40),
    SHOUTING(80),
    GENERATOR(120),
    CAR_ENGINE(400),
    GUNFIRE(1500),
    HEAVY_MACHINERY(3000),
    DISTRACTION(100);

    private final double radius;

    SoundType(double radius) {
        this.radius = radius;
    }

    public double getRadius() {
        return radius;
    }
}
