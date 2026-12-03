package com.zsim.core.components;

import com.zsim.core.navigation.GridPoint;
import com.zsim.core.navigation.NavigationProfile;

import java.util.LinkedHashMap;
import java.util.Map;

public final class RouteMemoryComponent implements Component {

    private static final int MAX_OBSTACLES = 128;

    private static final long BLOCKED_GOAL_DURATION = 900;

    public record Obstacle(
            long buildingId,
            double x,
            double y,
            double width,
            double height
    ) {

        public boolean overlaps(
                GridPoint tile,
                double size
        ) {

            double tx = tile.x() * size;
            double ty = tile.y() * size;

            return tx < x + width
                    && tx + size > x
                    && ty < y + height
                    && ty + size > y;
        }
    }

    private final Map<Long, Obstacle> obstacles =
            new LinkedHashMap<>();

    private final Map<Long, Long> blockedGoals =
            new LinkedHashMap<>();

    private double plannedX;
    private double plannedY;

    private NavigationProfile plannedProfile;

    private boolean dirty = true;

    public boolean remember(Obstacle obstacle) {

        boolean newObstacle =
                !obstacles.containsKey(
                        obstacle.buildingId()
                );

        obstacles.put(
                obstacle.buildingId(), obstacle
        );

        while (obstacles.size() > MAX_OBSTACLES) {

            obstacles.remove(
                    obstacles.keySet().iterator().next()
            );
        }

        dirty = true;

        return newObstacle;
    }

    public int getKnownObstacleCount() {
        return obstacles.size();
    }

    public boolean blocks(
            GridPoint point,
            double tileSize,
            long startBuilding,
            long goalBuilding
    ) {

        for (Obstacle obstacle : obstacles.values()) {

            if (obstacle.buildingId() == startBuilding
                    || obstacle.buildingId() == goalBuilding) {

                continue;
            }

            if (obstacle.overlaps(point, tileSize)) {
                return true;
            }
        }

        return false;
    }

    public void blockGoal(long buildingId, long time) {

        blockedGoals.put(
                buildingId,
                time + BLOCKED_GOAL_DURATION
        );

        dirty = true;
    }

    public boolean isGoalBlocked(
            long buildingId,
            long time
    ) {

        blockedGoals.values().removeIf(
                expiry -> expiry <= time
        );

        return blockedGoals.containsKey(buildingId);
    }

    public boolean matches(
            double x,
            double y,
            NavigationProfile profile
    ) {

        return !dirty
                && plannedProfile == profile
                && Math.abs(plannedX - x) < 0.001
                && Math.abs(plannedY - y) < 0.001;
    }

    public void planned(
            double x,
            double y,
            NavigationProfile profile
    ) {

        plannedX = x;
        plannedY = y;
        plannedProfile = profile;

        dirty = false;
    }

    public void invalidate() {
        dirty = true;
    }
}
