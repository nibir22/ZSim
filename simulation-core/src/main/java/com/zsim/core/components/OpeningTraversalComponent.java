package com.zsim.core.components;

import com.zsim.core.world.buildings.BuildingOpening;

import java.util.ArrayDeque;
import java.util.List;

public final class OpeningTraversalComponent
        implements Component {

    public record Point(double x, double y) {
    }

    private final long buildingId;

    private final BuildingOpening opening;

    private final boolean entering;

    private final double destinationX;
    private final double destinationY;

    private final ArrayDeque<Point> approach;

    public OpeningTraversalComponent(
            long buildingId,
            BuildingOpening opening,
            boolean entering,
            double destinationX,
            double destinationY,
            List<Point> approach
    ) {

        this.buildingId = buildingId;
        this.opening = opening;
        this.entering = entering;

        this.destinationX = destinationX;
        this.destinationY = destinationY;

        this.approach = new ArrayDeque<>(approach);
    }

    public long getBuildingId() {
        return buildingId;
    }

    public BuildingOpening getOpening() {
        return opening;
    }

    public boolean isEntering() {
        return entering;
    }

    public boolean matchesDestination(double x, double y) {

        return Math.hypot(
                x - destinationX,
                y - destinationY
        ) < 0.001;
    }

    public boolean isCrossing() {

        return approach.isEmpty();
    }

    public Point getTarget() {

        if (!approach.isEmpty()) {

            return approach.getFirst();
        }

        return entering
                ? new Point(
                        opening.getInsideX(),
                        opening.getInsideY()
                )
                : new Point(
                        opening.getOutsideX(),
                        opening.getOutsideY()
                );
    }

    public void advance() {

        if (!approach.isEmpty()) {
            approach.removeFirst();
        }
    }
}
