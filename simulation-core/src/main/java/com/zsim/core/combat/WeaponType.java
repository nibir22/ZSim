package com.zsim.core.combat;

public enum WeaponType {

    UNARMED(8),
    MELEE(24),
    FIREARM(45);

    private final double damage;

    WeaponType(double damage) {
        this.damage = damage;
    }

    public double getDamage() {
        return damage;
    }

    public boolean requiresAmmunition() {
        return this == FIREARM;
    }
}
