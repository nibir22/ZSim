package com.zsim.core.components;

import com.zsim.core.navigation.GridPoint;

import java.util.List;
import java.util.Objects;

public final class NavigationComponent implements Component {

    private List<GridPoint> path = List.of();
    private int waypointIndex;

    public void setPath(List<GridPoint> path) {

        this.path = List.copyOf(
                Objects.requireNonNull(path)
        );

        waypointIndex = 0;
    }

    public boolean hasPath() {
        return waypointIndex < path.size();
    }

    public GridPoint getNextWaypoint() {

        if (!hasPath()) {
            throw new IllegalStateException(
                    "No remaining waypoints."
            );
        }

        return path.get(waypointIndex);
    }

    public void advance() {
        if (hasPath()) {
            waypointIndex++;
        }
    }

    public List<GridPoint> getRemainingPath() {
        return path.subList(
                waypointIndex, path.size()
        );
    }

    public void clear() {
        path = List.of();
        waypointIndex = 0;
    }
}
