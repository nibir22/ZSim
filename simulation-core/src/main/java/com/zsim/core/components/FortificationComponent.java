package com.zsim.core.components;

import com.zsim.core.defense.BarricadeLevel;

public final class FortificationComponent implements Component {

    private BarricadeLevel level = BarricadeLevel.NONE;

    private double durability;

    private boolean fenced;
    private boolean staffedPerimeter;

    private boolean improvisedMaterialsAvailable = true;

    public FortificationComponent(
            boolean barricaded,
            boolean fenced
    ) {

        this.fenced = fenced;

        setBarricaded(barricaded);
    }

    public BarricadeLevel getLevel() {
        return level;
    }

    public double getDurability() {
        return durability;
    }

    public double getMaximumDurability() {
        return level.getDurability();
    }

    public boolean isBarricaded() {

        return getDurability() > 0;
    }

    public boolean isBreached() {
        return level != BarricadeLevel.NONE && durability <= 0;
    }

    public boolean hasImprovisedMaterials() {
        return improvisedMaterialsAvailable;
    }

    public void setBarricaded(boolean barricaded) {

        if (barricaded && !isBarricaded()) {

            completeConstruction(BarricadeLevel.IMPROVISED);

        } else if (!barricaded) {

            completeConstruction(BarricadeLevel.NONE);
        }
    }

    public void completeConstruction(BarricadeLevel newLevel) {

        level = newLevel;

        durability = newLevel.getDurability();

        if (newLevel != BarricadeLevel.NONE) {

            improvisedMaterialsAvailable = false;
        }
    }

    public void damage(double amount) {

        validate(amount);

        durability = Math.max(0, durability - amount);
    }

    public void repair(double amount) {

        validate(amount);

        durability = Math.min(
                getMaximumDurability(),
                durability + amount
        );
    }

    public boolean isFenced() {
        return fenced;
    }

    public void setFenced(boolean fenced) {

        this.fenced = fenced;
    }

    public boolean hasStaffedPerimeter() {
        return staffedPerimeter;
    }

    public void establishStaffedPerimeter(BarricadeLevel perimeterLevel) {
        fenced = true;
        staffedPerimeter = true;
        if (perimeterLevel.getDurability() > getMaximumDurability()) {
            completeConstruction(perimeterLevel);
        }
    }

    private void validate(double amount) {

        if (!Double.isFinite(amount) || amount < 0) {

            throw new IllegalArgumentException(
                    "Invalid barricade durability amount."
            );
        }
    }
}
