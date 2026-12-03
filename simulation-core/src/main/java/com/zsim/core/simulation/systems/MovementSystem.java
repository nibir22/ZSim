package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.defense.BuildingDefenseSystem;
import com.zsim.core.entities.Entity;
import com.zsim.core.navigation.*;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.stamina.StaminaModel;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.zombie.ZombieState;

import java.util.List;

public final class MovementSystem {

    private static final double EPSILON = 0.000001;

    private final Pathfinder pathfinder =
            new Pathfinder();

    private final HumanRoutePlanner humanRoutes =
            new HumanRoutePlanner();

    private final BuildingDefenseSystem defenses =
            new BuildingDefenseSystem();

    private record MovementResult(
            double movingSeconds,
            double exertionSeconds,
            double recoverySeconds
    ) {
    }

    private static final MovementResult STILL =
            new MovementResult(0, 0, 0);

    // Compatibility with existing movement tests.
    public void update(
            List<Entity> entities,
            TileMap map,
            double seconds
    ) {

        updateInternal(
                null, entities, map, seconds, 0
        );
    }

    public void update(
            WorldState world,
            List<Entity> entities,
            double seconds,
            long time
    ) {

        updateInternal(
                world,
                entities,
                world.getTileMap(),
                seconds,
                time
        );
    }

    private void updateInternal(
            WorldState world,
            List<Entity> entities,
            TileMap map,
            double seconds,
            long time
    ) {

        if (!Double.isFinite(seconds) || seconds < 0) {

            throw new IllegalArgumentException(
                    "Invalid movement duration."
            );
        }

        if (seconds == 0) {
            return;
        }

        for (Entity entity : entities) {

            updateEntity(
                    world, entity, map, seconds, time
            );
        }
    }

    private void updateEntity(
            WorldState world,
            Entity entity,
            TileMap map,
            double seconds,
            long time
    ) {

        if (entity.hasComponent(DrivingComponent.class) || entity.hasComponent(FerryPassenger.class)
                || entity.hasComponent(RoadPassenger.class)) {
            return;
        }

        ZombieComponent zombie = entity
                .getComponent(ZombieComponent.class)
                .orElse(null);

        boolean activeZombie =
                zombie != null && zombie.isActive();

        if (zombie != null && !activeZombie) {
            return;
        }

        boolean alive = entity
                .getComponent(HealthComponent.class)
                .map(HealthComponent::isAlive)
                .orElse(false);

        if (!activeZombie && !alive) {
            return;
        }

        boolean fleeing =
                !activeZombie
                && entity.getComponent(ActivityComponent.class)
                        .map(activity ->
                                activity.getCurrentActivity()
                                        == ActivityType.FLEEING)
                        .orElse(false);

        MovementResult result = move(
                world,
                entity,
                map,
                seconds,
                activeZombie,
                zombie,
                fleeing,
                time
        );

        if (StaminaModel.appliesTo(entity)) {

            boolean sprinting =
                    fleeing
                    && StaminaModel.getOrCreate(entity)
                            .canSprint();

            // Convert actual movement time into
            // equivalent physical exertion time.
            double adjustedMovement =
                    sprinting
                            ? result.exertionSeconds()
                            : result.recoverySeconds();

            double stationarySeconds = Math.max(
                    0,
                    seconds - result.movingSeconds()
            );

            StaminaModel.updateMovement(
                    entity,
                    adjustedMovement,
                    adjustedMovement + stationarySeconds,
                    fleeing
            );
        }
    }

    private MovementResult move(
            WorldState world,
            Entity entity,
            TileMap map,
            double seconds,
            boolean activeZombie,
            ZombieComponent zombie,
            boolean fleeing,
            long time
    ) {

        MovementComponent movement = entity.getComponent(MovementComponent.class).orElse(null);
        if (movement == null || !movement.hasDestination()) {
            return STILL;
        }

        int age = entity.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(18);
        if (!activeZombie && age < 3) {
            return STILL;
        }

        PositionComponent position = entity.getComponent(PositionComponent.class).orElse(null);
        NavigationComponent navigation = entity.getComponent(NavigationComponent.class).orElse(null);
        if (position == null || navigation == null) {
            return STILL;
        }

        double x = position.x();
        double y = position.y();

        double destinationX = movement.getDestinationX();
        double destinationY = movement.getDestinationY();

        if (!walkable(map, toGrid(map, x, y))
                || !walkable(
                        map,
                        toGrid(
                                map,
                                destinationX,
                                destinationY
                        )
                )) {

            stop(movement, navigation);

            return STILL;
        }

        boolean directPursuit =
                activeZombie
                && zombie.getState() == ZombieState.PURSUING
                && DirectNavigation.canTravel(
                        map,
                        x,
                        y,
                        destinationX,
                        destinationY
                );

        boolean humanNavigation =
                world != null
                && StaminaModel.appliesTo(entity);

        if (directPursuit) {

            navigation.clear();

        } else if (humanNavigation) {

            if (!humanRoutes.prepare(
                    world,
                    entity,
                    position,
                    movement,
                    navigation,
                    time
            )) {

                return STILL;
            }

        } else if (!prepareRoute(
                map, position, movement, navigation
        )) {

            return STILL;
        }

        double speed = movement.getSpeed();

        if (!activeZombie) {

            speed *= StaminaModel.movementMultiplier(
                    entity, fleeing
            );
        }

        if (!Double.isFinite(speed)
                || speed <= EPSILON) {

            return STILL;
        }

        double remainingTime = seconds;

        double movingSeconds = 0;
        double exertionSeconds = 0;
        double recoverySeconds = 0;

        double maximumStep = map.getTileSize() / 4.0;

        while (remainingTime > EPSILON
                && movement.hasDestination()) {

            boolean followingWaypoint = navigation.hasPath();

            double targetX;
            double targetY;

            if (followingWaypoint) {

                GridPoint waypoint =
                        navigation.getNextWaypoint();

                if (!walkable(map, waypoint)) {

                    stop(movement, navigation);

                    break;
                }

                targetX = (waypoint.x() + 0.5)
                        * map.getTileSize();

                targetY = (waypoint.y() + 0.5)
                        * map.getTileSize();

            } else {

                targetX = destinationX;
                targetY = destinationY;
            }

            double dx = targetX - x;
            double dy = targetY - y;

            double distance = Math.hypot(dx, dy);

            if (distance <= EPSILON) {

                if (followingWaypoint) {

                    navigation.advance();

                } else {

                    stop(movement, navigation);
                }

                continue;
            }

            GridPoint currentTile = toGrid(map, x, y);

            TerrainType terrain = map.getTerrain(
                    currentTile.x(),
                    currentTile.y()
            );

            double effectiveSpeed =
                    speed * terrain.getMovementMultiplier();

            if (effectiveSpeed <= EPSILON) {
                break;
            }

            double step = Math.min(
                    distance,
                    Math.min(
                            effectiveSpeed * remainingTime,
                            maximumStep
                    )
            );

            double nextX = x + dx / distance * step;
            double nextY = y + dy / distance * step;

            if (!walkable(
                    map,
                    toGrid(map, nextX, nextY)
            )) {

                stop(movement, navigation);

                break;
            }

            // Humans avoid unrelated buildings and
            // learn about newly encountered obstacles.
            if (humanNavigation
                    && !humanRoutes.allowsStep(
                            world,
                            entity,
                            movement,
                            navigation,
                            x, y,
                            nextX, nextY
                    )) {

                break;
            }

            if (world != null && !defenses.canEnter(
                    world, entity, x, y, nextX, nextY, time
            )) {

                if (humanNavigation) {

                    humanRoutes.onBlockedBoundary(
                            world, entity, movement, navigation,
                            x, y, nextX, nextY, time
                    );
                }

                break;
            }

            x = nextX;
            y = nextY;

            double usedTime =
                    step / effectiveSpeed;

            double exertion =
                    terrainExertion(terrain);

            remainingTime -= usedTime;

            movingSeconds += usedTime;

            exertionSeconds +=
                    usedTime * exertion;

            recoverySeconds +=
                    usedTime / exertion;

            if (step >= distance - EPSILON) {

                if (followingWaypoint) {

                    navigation.advance();

                } else {

                    stop(movement, navigation);
                }
            }
        }

        if (Math.hypot(
                x - position.x(),
                y - position.y()
        ) > EPSILON) {

            entity.addComponent(
                    new PositionComponent(x, y)
            );
        }

        return new MovementResult(
                movingSeconds,
                exertionSeconds,
                recoverySeconds
        );
    }

    private double terrainExertion(TerrainType terrain) {

        return switch (terrain) {

            case ROAD -> 0.85;
            case GRASS -> 1.0;
            case DIRT -> 1.1;
            case FARMLAND -> 1.25;
            case SAND -> 1.5;
            case FOREST -> 1.65;
            case WATER -> 1.0;
        };
    }

    private boolean prepareRoute(
            TileMap map,
            PositionComponent position,
            MovementComponent movement,
            NavigationComponent navigation
    ) {

        if (navigation.hasPath()) {
            return true;
        }

        GridPoint start = toGrid(
                map, position.x(), position.y()
        );

        GridPoint goal = toGrid(
                map,
                movement.getDestinationX(),
                movement.getDestinationY()
        );

        if (start.equals(goal)) {
            return true;
        }

        List<GridPoint> path =
                pathfinder.findPath(map, start, goal);

        if (path.isEmpty()) {

            stop(movement, navigation);

            return false;
        }

        navigation.setPath(
                path.getFirst().equals(start)
                        ? path.subList(1, path.size())
                        : path
        );

        return true;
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

    private boolean walkable(
            TileMap map,
            GridPoint point
    ) {

        return map.isInside(point.x(), point.y())
                && map.getTerrain(
                        point.x(), point.y()
                ).isWalkable();
    }

    private void stop(
            MovementComponent movement,
            NavigationComponent navigation
    ) {

        movement.clearDestination();
        navigation.clear();
    }
}
