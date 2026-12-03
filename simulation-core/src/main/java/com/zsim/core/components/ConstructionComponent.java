package com.zsim.core.components;

import com.zsim.core.defense.BarricadeLevel;

public final class ConstructionComponent
        implements Component {

    private long buildingId = -1;

    private BarricadeLevel targetLevel;

    private double progressSeconds;

    public boolean isActive() {
        return targetLevel != null;
    }

    public long getBuildingId() {
        return buildingId;
    }

    public BarricadeLevel getTargetLevel() {
        return targetLevel;
    }

    public double getProgressSeconds() {
        return progressSeconds;
    }

    public double getProgressFraction() {

        if (!isActive()) {
            return 0;
        }

        return Math.min(
                1,
                progressSeconds
                        / targetLevel.getConstructionSeconds()
        );
    }

    public void begin(
            long buildingId,
            BarricadeLevel level
    ) {

        this.buildingId = buildingId;
        this.targetLevel = level;

        progressSeconds = 0;
    }

    public void advance(double seconds) {

        if (isActive()) {

            progressSeconds += Math.max(0, seconds);
        }
    }

    public boolean isComplete() {

        return isActive()
                && progressSeconds >=
                    targetLevel.getConstructionSeconds();
    }

    public void clear() {

        buildingId = -1;
        targetLevel = null;
        progressSeconds = 0;
    }
}
