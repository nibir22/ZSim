package com.zsim.core.perception;

import com.zsim.core.components.BuildingComponent;
import com.zsim.core.components.PositionComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BuildingVisibility {

    private static final double CELL_SIZE = 50;

    private record Bounds(
            long id,
            double x,
            double y,
            double width,
            double height
    ) {

        boolean contains(double px, double py) {

            return px >= x
                    && px < x + width
                    && py >= y
                    && py < y + height;
        }
    }

    private final Map<Long, List<Bounds>> cells =
            new HashMap<>();

    private WorldState indexedWorld;

    public void initialize(WorldState world) {

        if (indexedWorld == world) {
            return;
        }

        indexedWorld = world;

        cells.clear();

        for (Entity entity : world.getEntities()) {

            BuildingComponent building = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            PositionComponent position = entity
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (building == null || position == null) {
                continue;
            }

            Bounds bounds = new Bounds(
                    entity.getId(),
                    position.x(),
                    position.y(),
                    building.width(),
                    building.height()
            );

            for (int cy = cell(bounds.y());
                 cy <= cell(bounds.y() + bounds.height());
                 cy++) {

                for (int cx = cell(bounds.x());
                     cx <= cell(bounds.x() + bounds.width());
                     cx++) {

                    cells.computeIfAbsent(
                            key(cx, cy),
                            ignored -> new ArrayList<>()
                    ).add(bounds);
                }
            }
        }
    }

    public long buildingAt(double x, double y) {

        List<Bounds> nearby = cells.get(
                key(cell(x), cell(y))
        );

        if (nearby == null) {
            return -1;
        }

        for (Bounds bounds : nearby) {

            if (bounds.contains(x, y)) {
                return bounds.id();
            }
        }

        return -1;
    }

    public boolean canSee(
            Entity observer,
            Entity target
    ) {

        PositionComponent from = observer
                .getComponent(PositionComponent.class)
                .orElse(null);

        PositionComponent to = target
                .getComponent(PositionComponent.class)
                .orElse(null);

        return from != null
                && to != null
                && canSee(
                        from.x(), from.y(),
                        to.x(), to.y()
                );
    }

    public boolean canSee(
            double ax,
            double ay,
            double bx,
            double by
    ) {

        long fromBuilding = buildingAt(ax, ay);
        long toBuilding = buildingAt(bx, by);

        // Indoor visibility is restricted to occupants
        // of the same building.
        if (fromBuilding != -1 || toBuilding != -1) {

            return fromBuilding != -1
                    && fromBuilding == toBuilding;
        }

        // Both agents are outdoors. Check whether a
        // building footprint intersects their sight line.
        int minX = cell(Math.min(ax, bx));
        int maxX = cell(Math.max(ax, bx));

        int minY = cell(Math.min(ay, by));
        int maxY = cell(Math.max(ay, by));

        for (int cy = minY; cy <= maxY; cy++) {

            for (int cx = minX; cx <= maxX; cx++) {

                List<Bounds> nearby =
                        cells.get(key(cx, cy));

                if (nearby == null) {
                    continue;
                }

                for (Bounds bounds : nearby) {

                    if (intersects(
                            bounds, ax, ay, bx, by
                    )) {

                        return false;
                    }
                }
            }
        }

        return true;
    }

    private boolean intersects(
            Bounds bounds,
            double ax,
            double ay,
            double bx,
            double by
    ) {

        // Slab-based segment/rectangle intersection.
        double min = 0;
        double max = 1;

        double dx = bx - ax;
        double dy = by - ay;

        if (Math.abs(dx) < 0.000001) {

            if (ax < bounds.x()
                    || ax > bounds.x() + bounds.width()) {

                return false;
            }

        } else {

            double t1 = (bounds.x() - ax) / dx;
            double t2 = (bounds.x()
                    + bounds.width() - ax) / dx;

            min = Math.max(min, Math.min(t1, t2));
            max = Math.min(max, Math.max(t1, t2));

            if (min > max) {
                return false;
            }
        }

        if (Math.abs(dy) < 0.000001) {

            if (ay < bounds.y()
                    || ay > bounds.y() + bounds.height()) {

                return false;
            }

        } else {

            double t1 = (bounds.y() - ay) / dy;
            double t2 = (bounds.y()
                    + bounds.height() - ay) / dy;

            min = Math.max(min, Math.min(t1, t2));
            max = Math.min(max, Math.max(t1, t2));
        }

        return min <= max;
    }

    private int cell(double coordinate) {

        return (int) Math.floor(
                coordinate / CELL_SIZE
        );
    }

    private long key(int x, int y) {

        return ((long) x << 32)
                | (y & 0xffffffffL);
    }
}
