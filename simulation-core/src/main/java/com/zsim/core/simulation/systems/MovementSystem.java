package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.navigation.Pathfinder;
import com.zsim.core.world.terrain.TileMap;

import java.util.List;
import java.util.Random;

public final class MovementSystem {

    private final Pathfinder pathfinder = new Pathfinder();

    public void update(
            List<Entity> humans,
            TileMap map,
            double seconds
    ) {

        for (Entity human : humans) {

            HealthComponent health = human
                    .getComponent(HealthComponent.class)
                    .orElseThrow();

            if (!health.isAlive()) {
                continue;
            }

            MovementComponent movement = human
                    .getComponent(MovementComponent.class)
                    .orElseThrow();

            NavigationComponent navigation = human
                    .getComponent(NavigationComponent.class)
                    .orElseThrow();

            PositionComponent position = human
                    .getComponent(PositionComponent.class)
                    .orElseThrow();

            if (!movement.hasDestination()) {
                chooseDestination(
                        map, position, movement
                );
            }

            if (!movement.hasDestination()) {
                continue;
            }

            if (!navigation.hasPath()) {

                GridPoint start = toGrid(
                        map, position.x(), position.y()
                );

                GridPoint goal = toGrid(
                        map,
                        movement.getDestinationX(),
                        movement.getDestinationY()
                );

                List<GridPoint> path = pathfinder.findPath(
                        map, start, goal
                );

                if (path.isEmpty()) {
                    movement.clearDestination();
                    continue;
                }

                if (start.equals(goal)) {
                    navigation.clear();
                } else {
                    navigation.setPath(path);
                }
            }

            moveAlongPath(
                    human,
                    map,
                    movement,
                    navigation,
                    position,
                    seconds
            );
        }
    }

    private void moveAlongPath(
            Entity human,
            TileMap map,
            MovementComponent movement,
            NavigationComponent navigation,
            PositionComponent position,
            double seconds
    ) {

        double x = position.x();
        double y = position.y();

        double remainingTime = seconds;
        double tileSize = map.getTileSize();

        while (remainingTime > 0.000001) {

            double targetX;
            double targetY;

            boolean followingPath = navigation.hasPath();

            if (followingPath) {

                GridPoint waypoint = navigation.getNextWaypoint();

                if (!map.getTerrain(
                        waypoint.x(), waypoint.y()
                ).isWalkable()) {

                    navigation.clear();
                    movement.clearDestination();
                    break;
                }

                targetX = (waypoint.x() + 0.5) * tileSize;
                targetY = (waypoint.y() + 0.5) * tileSize;

            } else {

                targetX = movement.getDestinationX();
                targetY = movement.getDestinationY();
            }

            double dx = targetX - x;
            double dy = targetY - y;
            double distance = Math.hypot(dx, dy);

            if (distance < 0.000001) {

                if (followingPath) {
                    navigation.advance();
                    continue;
                }

                movement.clearDestination();
                navigation.clear();
                break;
            }

            GridPoint currentTile = toGrid(map, x, y);

            if (!map.isInside(
                    currentTile.x(), currentTile.y()
            )) {
                movement.clearDestination();
                navigation.clear();
                break;
            }

            double multiplier = map.getTerrain(
                    currentTile.x(), currentTile.y()
            ).getMovementMultiplier();

            double speed = movement.getSpeed() * multiplier;

            if (speed <= 0) {
                movement.clearDestination();
                navigation.clear();
                break;
            }

            double step = Math.min(
                    distance,
                    speed * remainingTime
            );

            step = Math.min(step, tileSize / 4);

            double nextX = x + dx / distance * step;
            double nextY = y + dy / distance * step;

            if (!isWalkable(map, nextX, nextY)) {
                movement.clearDestination();
                navigation.clear();
                break;
            }

            x = nextX;
            y = nextY;

            remainingTime -= step / speed;

            if (step >= distance - 0.000001) {

                x = targetX;
                y = targetY;

                if (followingPath) {
                    navigation.advance();
                } else {
                    movement.clearDestination();
                    navigation.clear();
                    break;
                }
            }
        }

        if (x != position.x() || y != position.y()) {
            human.addComponent(new PositionComponent(x, y));
        }
    }

    private void chooseDestination(
            TileMap map,
            PositionComponent position,
            MovementComponent movement
    ) {

        Random random = movement.getRandom();

        for (int attempt = 0; attempt < 10; attempt++) {

            double angle = random.nextDouble() * Math.PI * 2;
            double distance = 30 + random.nextDouble() * 150;

            double x = position.x() + Math.cos(angle) * distance;
            double y = position.y() + Math.sin(angle) * distance;

            if (isWalkable(map, x, y)) {
                movement.setDestination(x, y);
                return;
            }
        }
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

    private boolean isWalkable(
            TileMap map,
            double x,
            double y
    ) {

        if (x < 0 || y < 0
                || x >= map.getWorldWidth()
                || y >= map.getWorldHeight()) {
            return false;
        }

        GridPoint point = toGrid(map, x, y);

        return map.getTerrain(
                point.x(), point.y()
        ).isWalkable();
    }
}
