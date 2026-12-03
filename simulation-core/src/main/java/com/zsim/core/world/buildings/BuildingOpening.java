package com.zsim.core.world.buildings;

import com.zsim.core.defense.BarricadeLevel;

public final class BuildingOpening {

    private final int id;
    private final OpeningType type;

    private final double x;
    private final double y;

    private final double normalX;
    private final double normalY;

    private double integrity;
    private boolean open;

    private BarricadeLevel barricadeLevel =
            BarricadeLevel.NONE;

    private double barricadeDurability;

    public BuildingOpening(
            int id,
            OpeningType type,
            double x,
            double y,
            double normalX,
            double normalY
    ) {

        this.id = id;
        this.type = type;
        this.x = x;
        this.y = y;
        this.normalX = normalX;
        this.normalY = normalY;

        integrity = type.getMaximumIntegrity();
    }

    public int getId() { return id; }

    public OpeningType getType() { return type; }

    public double getX() { return x; }

    public double getY() { return y; }

    public double getOutsideX() { return x + normalX * 0.75; }

    public double getOutsideY() { return y + normalY * 0.75; }

    public double getInsideX() { return x - normalX * 0.75; }

    public double getInsideY() { return y - normalY * 0.75; }

    public double getIntegrity() { return integrity; }

    public boolean isDestroyed() { return integrity <= 0; }

    public boolean isOpen() {

        return open || isDestroyed();
    }

    public void setOpen(boolean open) {

        if (!isBarricaded()) {
            this.open = open;
        }
    }

    public BarricadeLevel getBarricadeLevel() {

        return barricadeLevel;
    }

    public double getBarricadeDurability() {

        return barricadeDurability;
    }

    public boolean isBarricaded() {

        return barricadeDurability > 0;
    }

    public boolean isPassable() {

        return !isBarricaded() && isOpen();
    }

    public boolean allowsVisibility() {

        return !isBarricaded()
                && (type == OpeningType.WINDOW || isOpen());
    }

    public void barricade(BarricadeLevel level) {

        barricadeLevel = level;
        barricadeDurability = level.getDurability();

        if (level != BarricadeLevel.NONE) {
            open = false;
        }
    }

    public void damageBarricade(double amount) {

        validate(amount);

        barricadeDurability = Math.max(
                0, barricadeDurability - amount
        );
    }

    public void repairBarricade(double amount) {

        validate(amount);

        barricadeDurability = Math.min(
                barricadeLevel.getDurability(),
                barricadeDurability + amount
        );
    }

    public void damage(double amount) {

        validate(amount);

        double absorbed = Math.min(
                amount, barricadeDurability
        );

        damageBarricade(absorbed);

        integrity = Math.max(
                0, integrity - (amount - absorbed)
        );
    }

    public double distanceTo(double x, double y) {

        return Math.hypot(this.x - x, this.y - y);
    }

    private void validate(double amount) {

        if (!Double.isFinite(amount) || amount < 0) {

            throw new IllegalArgumentException(
                    "Invalid opening damage."
            );
        }
    }
}
