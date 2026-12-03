package com.zsim.core.zombie;

public enum ZombieVariant {

    WALKER(0.45, 0.85, 100, 5, 30, 25),
    ALPHA(2.2, 3.0, 250, 12, 10, 35);

    // Compatibility with previous tests.
    public static final ZombieVariant SPRINTER = ALPHA;

    private final double minimumSpeed;
    private final double maximumSpeed;
    private final double health;
    private final double attackDamage;
    private final long attackCooldown;
    private final double detectionRadius;

    ZombieVariant(
            double minimumSpeed,
            double maximumSpeed,
            double health,
            double attackDamage,
            long attackCooldown,
            double detectionRadius
    ) {

        this.minimumSpeed = minimumSpeed;
        this.maximumSpeed = maximumSpeed;
        this.health = health;
        this.attackDamage = attackDamage;
        this.attackCooldown = attackCooldown;
        this.detectionRadius = detectionRadius;
    }

    public double getMinimumSpeed() {
        return minimumSpeed;
    }

    public double getMaximumSpeed() {
        return maximumSpeed;
    }

    public double getHealth() {
        return health;
    }

    public double getAttackDamage() {
        return attackDamage;
    }

    public long getAttackCooldown() {
        return attackCooldown;
    }

    public double getDetectionRadius() {
        return detectionRadius;
    }
}
