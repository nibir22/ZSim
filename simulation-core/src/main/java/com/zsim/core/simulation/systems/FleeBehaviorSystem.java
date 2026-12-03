package com.zsim.core.simulation.systems;

import com.zsim.core.perception.BuildingVisibility;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.navigation.Pathfinder;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.spatial.SpatialIndex;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.zombie.ZombieConfig;

import java.util.List;
import java.util.OptionalLong;

public final class FleeBehaviorSystem {

    private static final long DECISION_INTERVAL = 15;

    private static final long RETRY_INTERVAL = 30;

    private static final double[] ESCAPE_ANGLES = {
            0,
            Math.PI / 4,
            -Math.PI / 4,
            Math.PI / 2,
            -Math.PI / 2,
            Math.PI
    };

    private static final double[] ESCAPE_SCALES = {
            1.0, 0.5
    };

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    private final SpatialIndex zombiesNearby =
            new SpatialIndex(40);

    private final Pathfinder pathfinder =
            new Pathfinder();

    private record Escape(
            double x,
            double y,
            List<GridPoint> path,
            double score
    ) {
    }

    public void update(
            WorldState world,
            List<Entity> humans,
            long time
    ) {

        visibility.initialize(world);

        zombiesNearby.clear();

        for (Entity entity : humans) {

            boolean activeZombie = entity
                    .getComponent(ZombieComponent.class)
                    .map(ZombieComponent::isActive)
                    .orElse(false);

            if (activeZombie) {
                zombiesNearby.insert(entity);
            }
        }

        for (Entity human : humans) {

            boolean alive = human
                    .getComponent(HealthComponent.class)
                    .map(HealthComponent::isAlive)
                    .orElse(false);

            if (alive) {
                updateHuman(world, human, time);
            }
        }
    }

    private void updateHuman(
            WorldState world,
            Entity human,
            long time
    ) {

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElse(null);

        ActivityComponent activity = human
                .getComponent(ActivityComponent.class)
                .orElse(null);

        HumanComponent identity = human
                .getComponent(HumanComponent.class)
                .orElse(null);

        if (position == null
                || movement == null
                || activity == null
                || identity == null
                || identity.age() < 3
                || !human.hasComponent(
                        NavigationComponent.class
                )) {

            return;
        }

        Entity zombie = zombiesNearby.findNearest(
                position.x(),
                position.y(),
                ZombieConfig.HUMAN_DETECTION_RADIUS,
                candidate -> visibility.canSee(
                        human, candidate
                )
        );

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        if (zombie != null) {

            human.getComponent(ShelterSeekingComponent.class)
                    .ifPresent(ShelterSeekingComponent::clear);

            if (threat == null) {

                threat = new ThreatComponent();

                human.addComponent(threat);
            }

            handleVisibleThreat(
                    world,
                    human,
                    zombie,
                    threat,
                    position,
                    movement,
                    activity,
                    time
            );

            return;
        }

        if (threat == null) {
            return;
        }

        threat.forgetExpired(time);

        boolean travellingToShelter = human
                .getComponent(ShelterSeekingComponent.class)
                .map(ShelterSeekingComponent::hasTarget)
                .orElse(false);

        if (travellingToShelter
                && !threat.isActivelyFleeing()) {
            return;
        }

        handleRememberedThreat(
                world,
                human,
                threat,
                position,
                movement,
                activity,
                time
        );
    }

    private void handleVisibleThreat(
            WorldState world,
            Entity human,
            Entity zombie,
            ThreatComponent threat,
            PositionComponent position,
            MovementComponent movement,
            ActivityComponent activity,
            long time
    ) {

        PositionComponent danger = zombie
                .getComponent(PositionComponent.class)
                .orElseThrow();

        boolean newEmergency =
                !threat.isActivelyFleeing();

        threat.observe(
                zombie.getId(),
                danger.x(),
                danger.y(),
                time
        );

        setActivity(activity, ActivityType.FLEEING);

        if (newEmergency) {

            stop(human);

            human.getComponent(LeisureComponent.class)
                    .ifPresent(LeisureComponent::reset);

            human.getComponent(IndoorMovementComponent.class)
                    .ifPresent(IndoorMovementComponent::reset);
        }

        if (!newEmergency
                && time < threat.getNextDecisionTime()) {

            return;
        }

        double currentDistance = Math.hypot(
                position.x() - danger.x(),
                position.y() - danger.y()
        );

        boolean destinationStillUseful =
                movement.hasDestination()
                && Math.hypot(
                        movement.getDestinationX() - danger.x(),
                        movement.getDestinationY() - danger.y()
                ) > currentDistance + 15
                && !threat.isDangerous(
                        movement.getDestinationX(),
                        movement.getDestinationY(),
                        time
                );

        if (!newEmergency && destinationStillUseful) {

            threat.setNextDecisionTime(
                    time + DECISION_INTERVAL
            );

            return;
        }

        boolean found = chooseEscape(
                world.getTileMap(),
                human,
                position,
                danger.x(),
                danger.y(),
                threat,
                time
        );

        threat.setNextDecisionTime(
                time + (found
                        ? DECISION_INTERVAL
                        : RETRY_INTERVAL)
        );
    }

    private void handleRememberedThreat(
            WorldState world,
            Entity human,
            ThreatComponent threat,
            PositionComponent position,
            MovementComponent movement,
            ActivityComponent activity,
            long time
    ) {

        boolean currentPositionDangerous =
                threat.isDangerous(
                        position.x(),
                        position.y(),
                        time
                );

        if (threat.isActivelyFleeing()) {

            // Finish a valid escape even if the zombie
            // has disappeared from immediate perception.
            if (movement.hasDestination()) {

                setActivity(
                        activity,
                        ActivityType.FLEEING
                );

                return;
            }

            threat.beginRefuge(time);
        }

        if (threat.isTakingRefuge()) {

            setActivity(
                    activity,
                    ActivityType.SEEKING_SHELTER
            );

            if (movement.hasDestination()) {
                return;
            }

            if (currentPositionDangerous
                    && time >= threat.getNextDecisionTime()) {

                ThreatComponent.ThreatMemory danger =
                        nearestMemory(
                                threat,
                                position
                        );

                if (danger != null) {

                    chooseEscape(
                            world.getTileMap(),
                            human,
                            position,
                            danger.x(),
                            danger.y(),
                            threat,
                            time
                    );
                }

                threat.setNextDecisionTime(
                        time + RETRY_INTERVAL
                );

                return;
            }

            if (time < threat.getRefugeUntil()) {
                return;
            }

            if (!currentPositionDangerous
                    && routineLocationsAreSafe(
                            world, human, threat, time
                    )) {

                threat.resumeNormal();

                stop(human);

                setActivity(
                        activity,
                        ActivityType.IDLE
                );
            }

            return;
        }

        // A recovered civilian still remembers danger.
        // Interrupt new movement orders that would lead
        // directly back into a remembered dangerous area.
        boolean unsafeDestination =
                movement.hasDestination()
                && threat.isDangerous(
                        movement.getDestinationX(),
                        movement.getDestinationY(),
                        time
                );

        // A planned evacuation already leads away from remembered danger.
        if (movement.hasDestination() && !unsafeDestination && human.hasComponent(EvacuationOrder.class)) {
            return;
        }

        if (currentPositionDangerous || unsafeDestination) {

            stop(human);

            threat.beginRefuge(time);

            setActivity(
                    activity,
                    ActivityType.SEEKING_SHELTER
            );
        }
    }

    private boolean routineLocationsAreSafe(
            WorldState world,
            Entity human,
            ThreatComponent threat,
            long time
    ) {

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElse(null);

        if (residence != null
                && !buildingIsSafe(
                        world,
                        residence.getPreferredShelterId(),
                        threat,
                        time
                )) {

            return false;
        }

        OccupationComponent occupation = human
                .getComponent(OccupationComponent.class)
                .orElse(null);

        return occupation == null
                || buildingIsSafe(
                        world,
                        occupation.getWorkplaceId(),
                        threat,
                        time
                );
    }

    private boolean buildingIsSafe(
            WorldState world,
            OptionalLong buildingId,
            ThreatComponent threat,
            long time
    ) {

        if (buildingId.isEmpty()) {
            return true;
        }

        Entity building = world
                .getEntity(buildingId.getAsLong())
                .orElse(null);

        if (building == null) {
            return true;
        }

        PositionComponent position = building
                .getComponent(PositionComponent.class)
                .orElse(null);

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElse(null);

        if (position == null || structure == null) {
            return true;
        }

        return !threat.isDangerous(
                position.x() + structure.width() / 2,
                position.y() + structure.height() / 2,
                time
        );
    }

    private ThreatComponent.ThreatMemory nearestMemory(
            ThreatComponent threat,
            PositionComponent position
    ) {

        ThreatComponent.ThreatMemory best = null;

        double bestDistance = Double.POSITIVE_INFINITY;

        for (var memory : threat.getMemories()) {

            double distance = Math.hypot(
                    memory.x() - position.x(),
                    memory.y() - position.y()
            );

            if (distance < bestDistance) {

                best = memory;
                bestDistance = distance;
            }
        }

        return best;
    }

    private boolean chooseEscape(
            TileMap map,
            Entity human,
            PositionComponent position,
            double dangerX,
            double dangerY,
            ThreatComponent threat,
            long time
    ) {

        double angle = Math.atan2(
                position.y() - dangerY,
                position.x() - dangerX
        );

        GridPoint start = toGrid(
                map, position.x(), position.y()
        );

        double currentSafety = threat.distanceToDanger(
                position.x(), position.y(), time
        );

        double currentThreatDistance = Math.hypot(
                position.x() - dangerX,
                position.y() - dangerY
        );

        Escape best = null;

        for (double offset : ESCAPE_ANGLES) {

            for (double scale : ESCAPE_SCALES) {

                double distance =
                        ZombieConfig.FLEE_DISTANCE * scale;

                double x = position.x()
                        + Math.cos(angle + offset) * distance;

                double y = position.y()
                        + Math.sin(angle + offset) * distance;

                GridPoint goal = toGrid(map, x, y);

                if (start.equals(goal)
                        || !isWalkable(map, goal)) {

                    continue;
                }

                double threatDistance = Math.hypot(
                        x - dangerX,
                        y - dangerY
                );

                if (threatDistance
                        <= currentThreatDistance + 5) {

                    continue;
                }

                double safety = threat.distanceToDanger(
                        x, y, time
                );

                if (safety <= currentSafety + 5) {
                    continue;
                }

                List<GridPoint> path =
                        pathfinder.findPath(
                                map, start, goal
                        );

                if (path.isEmpty()) {
                    continue;
                }

                double minimumSafety = routeSafety(
                        map,
                        path,
                        threat,
                        time
                );

                // Allow small local detours but reject
                // routes that move deeply into danger.
                if (minimumSafety
                        < currentSafety - map.getTileSize()) {

                    continue;
                }

                double score = safety
                        + minimumSafety * 0.5
                        - path.size()
                                * map.getTileSize() * 0.25;

                if (best == null
                        || score > best.score()) {

                    best = new Escape(
                            x, y, path, score
                    );
                }
            }
        }

        if (best == null) {

            stop(human);

            return false;
        }

        NavigationComponent navigation = human
                .getComponent(NavigationComponent.class)
                .orElseThrow();

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElseThrow();

        List<GridPoint> path = best.path();

        if (path.getFirst().equals(start)) {

            navigation.setPath(
                    path.subList(1, path.size())
            );

        } else {

            navigation.setPath(path);
        }

        movement.setDestination(
                best.x(),
                best.y()
        );

        return true;
    }

    private double routeSafety(
            TileMap map,
            List<GridPoint> path,
            ThreatComponent threat,
            long time
    ) {

        double minimum = Double.POSITIVE_INFINITY;

        for (GridPoint point : path) {

            double x = (point.x() + 0.5)
                    * map.getTileSize();

            double y = (point.y() + 0.5)
                    * map.getTileSize();

            minimum = Math.min(
                    minimum,
                    threat.distanceToDanger(x, y, time)
            );
        }

        return minimum;
    }

    private boolean isWalkable(
            TileMap map,
            GridPoint point
    ) {

        return map.isInside(point.x(), point.y())
                && map.getTerrain(
                        point.x(),
                        point.y()
                ).isWalkable();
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

    private void setActivity(
            ActivityComponent activity,
            ActivityType type
    ) {

        activity.setIntendedActivity(type);
        activity.setCurrentActivity(type);
    }

    private void stop(Entity human) {

        human.getComponent(MovementComponent.class)
                .ifPresent(MovementComponent::clearDestination);

        human.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);
    }
}
