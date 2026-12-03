package com.zsim.core.spatial;

import com.zsim.core.components.PositionComponent;
import com.zsim.core.entities.Entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class SpatialIndex {

    private final double cellSize;

    private final Map<Long, List<Entity>> cells =
            new HashMap<>();

    private final ArrayDeque<List<Entity>> reusableBuckets = new ArrayDeque<>();

    public SpatialIndex(double cellSize) {

        if (!Double.isFinite(cellSize) || cellSize <= 0) {

            throw new IllegalArgumentException(
                    "Invalid spatial cell size."
            );
        }

        this.cellSize = cellSize;
    }

    public void clear() {
        for (List<Entity> bucket : cells.values()) {
            bucket.clear();
            reusableBuckets.addLast(bucket);
        }
        cells.clear();
    }

    public void insert(Entity entity) {

        PositionComponent position = entity
                .getComponent(PositionComponent.class)
                .orElse(null);

        if (position == null) {
            return;
        }

        long key = key(
                cell(position.x()),
                cell(position.y())
        );

        cells.computeIfAbsent(key, ignored -> {
            List<Entity> bucket = reusableBuckets.pollLast();
            return bucket == null ? new ArrayList<>() : bucket;
        }).add(entity);
    }

    public Entity findNearest(
            double x,
            double y,
            double radius
    ) {

        return findNearest(
                x, y, radius, entity -> true
        );
    }

    public Entity findNearest(
            double x,
            double y,
            double radius,
            Predicate<Entity> filter
    ) {

        if (!Double.isFinite(radius) || radius < 0) {

            throw new IllegalArgumentException(
                    "Invalid query radius."
            );
        }

        if (cells.isEmpty()) {
            return null;
        }

        int minX = cell(x - radius);
        int maxX = cell(x + radius);

        int minY = cell(y - radius);
        int maxY = cell(y + radius);

        double bestDistance = radius * radius;

        Entity nearest = null;

        for (int cy = minY; cy <= maxY; cy++) {

            for (int cx = minX; cx <= maxX; cx++) {

                List<Entity> entities = cells.get(
                        key(cx, cy)
                );

                if (entities == null) {
                    continue;
                }

                for (Entity entity : entities) {

                    PositionComponent position = entity
                            .getComponent(
                                    PositionComponent.class
                            )
                            .orElseThrow();

                    double dx = position.x() - x;
                    double dy = position.y() - y;

                    double distance = dx * dx + dy * dy;

                    if (distance > bestDistance) {
                        continue;
                    }

                    if (!filter.test(entity)) {
                        continue;
                    }

                    if (distance < bestDistance
                            || nearest == null
                            || (distance == bestDistance
                            && entity.getId()
                                    < nearest.getId())) {

                        bestDistance = distance;
                        nearest = entity;
                    }
                }
            }
        }

        return nearest;
    }

    public List<Entity> findWithin(
            double x,
            double y,
            double radius
    ) {

        List<Entity> result = new ArrayList<>();

        double radiusSquared = radius * radius;

        for (int cy = cell(y - radius);
             cy <= cell(y + radius);
             cy++) {

            for (int cx = cell(x - radius);
                 cx <= cell(x + radius);
                 cx++) {

                List<Entity> entities =
                        cells.get(key(cx, cy));

                if (entities == null) {
                    continue;
                }

                for (Entity entity : entities) {

                    PositionComponent position = entity
                            .getComponent(
                                    PositionComponent.class
                            )
                            .orElseThrow();

                    double dx = position.x() - x;
                    double dy = position.y() - y;

                    if (dx * dx + dy * dy
                            <= radiusSquared) {

                        result.add(entity);
                    }
                }
            }
        }

        return result;
    }

    public List<Entity> findInRectangle(
            double minX, double minY, double maxX, double maxY
    ) {
        List<Entity> result = new ArrayList<>();
        for (int cy = cell(minY); cy <= cell(maxY); cy++) {
            for (int cx = cell(minX); cx <= cell(maxX); cx++) {
                List<Entity> bucket = cells.get(key(cx, cy));
                if (bucket == null) {
                    continue;
                }

                for (Entity entity : bucket) {
                    PositionComponent position = entity.getComponent(PositionComponent.class).orElseThrow();
                    if (position.x() >= minX && position.x() < maxX
                            && position.y() >= minY && position.y() < maxY) {
                        result.add(entity);
                    }
                }
            }
        }
        return result;
    }

    private int cell(double coordinate) {

        return (int) Math.floor(
                coordinate / cellSize
        );
    }

    private long key(int x, int y) {

        // Long.hashCode XORs the two halves. Mix one axis so nearby diagonals
        // do not all land in the same HashMap bucket.
        int mixedX = x * 0x9E3779B1;
        return ((long) mixedX << 32) | (y & 0xffffffffL);
    }
}
