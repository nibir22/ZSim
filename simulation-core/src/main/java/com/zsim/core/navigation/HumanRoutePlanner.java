package com.zsim.core.navigation;

import com.zsim.core.components.*;
import com.zsim.core.defense.BuildingDefenseSystem;
import com.zsim.core.entities.Entity;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import java.util.List;

public final class HumanRoutePlanner {

    private final Pathfinder pathfinder =
            new Pathfinder();

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    public NavigationProfile profile(Entity human) {

        ActivityType activity = human
                .getComponent(ActivityComponent.class)
                .map(ActivityComponent::getCurrentActivity)
                .orElse(ActivityType.IDLE);

        if (activity == ActivityType.FLEEING) {

            return NavigationProfile.FLEEING;
        }

        if (human.hasComponent(
                OutbreakAwarenessComponent.class
        )) {

            return NavigationProfile.SURVIVOR;
        }

        return NavigationProfile.CIVILIAN;
    }

    public boolean prepare(
            WorldState world,
            Entity human,
            PositionComponent position,
            MovementComponent movement,
            NavigationComponent navigation,
            long time
    ) {

        visibility.initialize(world);

        TileMap map = world.getTileMap();

        RouteMemoryComponent memory = memory(human);

        double destinationX = movement.getDestinationX();
        double destinationY = movement.getDestinationY();

        long startBuilding = visibility.buildingAt(
                position.x(), position.y()
        );

        long goalBuilding = visibility.buildingAt(
                destinationX, destinationY
        );

        if (memory.isGoalBlocked(goalBuilding, time)) {

            stop(movement, navigation);

            return false;
        }

        NavigationProfile profile = profile(human);

        GridPoint start = toGrid(
                map, position.x(), position.y()
        );

        GridPoint goal = toGrid(
                map, destinationX, destinationY
        );

        if (memory.matches(
                destinationX, destinationY, profile
        ) && navigation.hasPath()) {

            return true;
        }

        if (start.equals(goal)) {

            navigation.clear();

            memory.planned(
                    destinationX, destinationY, profile
            );

            return true;
        }

        // Preserve the flee system's original
        // danger-aware path whenever possible.
        if (profile == NavigationProfile.FLEEING
                && navigation.hasPath()
                && memory.getKnownObstacleCount() == 0) {

            memory.planned(
                    destinationX, destinationY, profile
            );

            return true;
        }

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        double minimumSafety = threat == null
                ? 0
                : Math.max(
                        0,
                        Math.min(
                                60,
                                threat.distanceToDanger(
                                        position.x(),
                                        position.y(),
                                        time
                                )
                        ) - map.getTileSize()
                );

        List<GridPoint> path = pathfinder.findPath(
                map,
                start,
                goal,
                profile,
                point -> {

                    if (point.equals(start)) {
                        return true;
                    }

                    if (memory.blocks(
                            point,
                            map.getTileSize(),
                            startBuilding,
                            goalBuilding
                    )) {

                        return false;
                    }

                    if (threat != null
                            && minimumSafety > 0) {

                        double x = (point.x() + 0.5)
                                * map.getTileSize();

                        double y = (point.y() + 0.5)
                                * map.getTileSize();

                        return threat.distanceToDanger(
                                x, y, time
                        ) >= minimumSafety;
                    }

                    return true;
                }
        );

        if (path.isEmpty()) {

            stop(movement, navigation);

            return false;
        }

        navigation.setPath(
                path.getFirst().equals(start)
                        ? path.subList(1, path.size())
                        : path
        );

        memory.planned(
                destinationX,
                destinationY,
                profile
        );

        return true;
    }

    public boolean allowsStep(
            WorldState world,
            Entity human,
            MovementComponent movement,
            NavigationComponent navigation,
            double fromX,
            double fromY,
            double toX,
            double toY
    ) {

        visibility.initialize(world);

        long currentBuilding =
                visibility.buildingAt(fromX, fromY);

        long nextBuilding =
                visibility.buildingAt(toX, toY);

        long destinationBuilding =
                visibility.buildingAt(
                        movement.getDestinationX(),
                        movement.getDestinationY()
                );

        // Entering an intended destination is allowed
        // subject to the actual barricade rules.
        if (nextBuilding < 0
                || nextBuilding == currentBuilding
                || nextBuilding == destinationBuilding) {

            return true;
        }

        // Do not casually walk through somebody's
        // house just because it is on the shortest route.
        Entity building = world
                .getEntity(nextBuilding)
                .orElse(null);

        if (building == null) {
            return true;
        }

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        PositionComponent origin = building
                .getComponent(PositionComponent.class)
                .orElseThrow();

        boolean learned = memory(human).remember(
                new RouteMemoryComponent.Obstacle(
                        nextBuilding,
                        origin.x(),
                        origin.y(),
                        structure.width(),
                        structure.height()
                )
        );

        navigation.clear();

        if (!learned) {

            // The navigation grid may be too coarse
            // to represent a narrow passage. Release
            // the objective so the AI can reconsider.
            movement.clearDestination();
        }

        return false;
    }

    public void onBlockedBoundary(
            WorldState world,
            Entity human,
            MovementComponent movement,
            NavigationComponent navigation,
            double fromX,
            double fromY,
            double toX,
            double toY,
            long time
    ) {

        visibility.initialize(world);

        long currentBuilding =
                visibility.buildingAt(fromX, fromY);

        long nextBuilding =
                visibility.buildingAt(toX, toY);

        // Leaving a sealed building must still obey
        // our containment and dismantling mechanics.
        if (currentBuilding >= 0
                || nextBuilding < 0) {

            return;
        }

        boolean ownShelter = human
                .getComponent(ResidenceComponent.class)
                .map(residence ->
                        residence.getPreferredShelterId()
                                .orElse(-1)
                                == nextBuilding)
                .orElse(false);

        boolean openingPerimeter = world.getEntity(nextBuilding)
                .map(building -> BuildingDefenseSystem.canDismantleStaffedPerimeter(human, building))
                .orElse(false);
        if ((ownShelter || openingPerimeter) && profile(human) != NavigationProfile.FLEEING) {

            return;
        }

        // Remember that the intended building was
        // inaccessible when we actually reached it.
        memory(human).blockGoal(nextBuilding, time);

        stop(movement, navigation);
    }

    private RouteMemoryComponent memory(Entity human) {

        return human
                .getComponent(RouteMemoryComponent.class)
                .orElseGet(() -> {

                    var created = new RouteMemoryComponent();

                    human.addComponent(created);

                    return created;
                });
    }

    private GridPoint toGrid(
            TileMap map,
            double x,
            double y
    ) {

        return new GridPoint(
                (int) Math.floor(x / map.getTileSize()),
                (int) Math.floor(y / map.getTileSize())
        );
    }

    private void stop(
            MovementComponent movement,
            NavigationComponent navigation
    ) {

        movement.clearDestination();
        navigation.clear();
    }
}
