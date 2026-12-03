package com.zsim.core.components;

public final class IndoorMovementComponent implements Component {

    private long buildingId = -1;
    private long nextDecisionTime;

    private double targetX;
    private double targetY;

    public long getBuildingId() {
        return buildingId;
    }

    public long getNextDecisionTime() {
        return nextDecisionTime;
    }

    public double getTargetX() {
        return targetX;
    }

    public double getTargetY() {
        return targetY;
    }

    public void setTarget(
            long buildingId,
            double x,
            double y,
            long nextDecisionTime
    ) {

        this.buildingId = buildingId;
        this.targetX = x;
        this.targetY = y;
        this.nextDecisionTime = nextDecisionTime;
    }

    public void reset() {
        buildingId = -1;
        nextDecisionTime = 0;
    }
}
