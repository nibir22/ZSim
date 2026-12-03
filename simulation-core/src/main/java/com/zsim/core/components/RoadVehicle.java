package com.zsim.core.components;

public final class RoadVehicle implements Component {

    private static final double MAX_CONDITION = 100;
    private static final double MIN_ROADWORTHY_CONDITION = 20;
    private static final double METERS_PER_CONDITION_POINT = 400;

    private double remainingRange;
    private double condition;
    private Long driverId;

    public RoadVehicle(double remainingRange) {
        this(remainingRange, MAX_CONDITION);
    }

    public RoadVehicle(double remainingRange, double condition) {
        if (!Double.isFinite(remainingRange) || remainingRange < 0) {
            throw new IllegalArgumentException("Invalid vehicle range.");
        }
        if (!Double.isFinite(condition) || condition < 0 || condition > MAX_CONDITION) {
            throw new IllegalArgumentException("Invalid vehicle condition.");
        }
        this.remainingRange = remainingRange;
        this.condition = condition;
    }

    public double getRemainingRange() {
        return remainingRange;
    }

    public double getCondition() {
        return condition;
    }

    public boolean needsRepair() {
        return condition <= MIN_ROADWORTHY_CONDITION;
    }

    public void repair(double amount) {
        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException("Invalid vehicle repair amount.");
        }
        condition = Math.min(MAX_CONDITION, condition + amount);
    }

    public Long getDriverId() {
        return driverId;
    }

    public void board(long driverId) {
        if (this.driverId != null) {
            throw new IllegalStateException("Vehicle already in use.");
        }
        if (needsRepair()) {
            throw new IllegalStateException("Vehicle needs repair.");
        }
        this.driverId = driverId;
    }

    public void park() {
        driverId = null;
    }

    public void addFuel(double range) {
        double total = remainingRange + range;
        if (!Double.isFinite(total) || range <= 0) {
            throw new IllegalArgumentException("Invalid refuelling range.");
        }
        remainingRange = total;
    }

    public double travel(double distance) {
        if (!Double.isFinite(distance) || distance < 0) {
            throw new IllegalArgumentException("Invalid vehicle travel distance.");
        }
        if (needsRepair()) {
            return 0;
        }
        double mechanicalRange = (condition - MIN_ROADWORTHY_CONDITION) * METERS_PER_CONDITION_POINT;
        double travelled = Math.min(distance, Math.min(remainingRange, mechanicalRange));
        condition = travelled >= mechanicalRange ? MIN_ROADWORTHY_CONDITION
                : condition - travelled / METERS_PER_CONDITION_POINT;
        remainingRange -= travelled;
        return travelled;
    }
}
