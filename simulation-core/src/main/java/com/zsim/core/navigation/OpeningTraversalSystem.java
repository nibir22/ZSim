package com.zsim.core.navigation;

import com.zsim.core.components.*;
import com.zsim.core.components.OpeningTraversalComponent.Point;
import com.zsim.core.entities.Entity;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.stamina.StaminaModel;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.buildings.BuildingOpening;
import com.zsim.core.zombie.ZombieVariant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class OpeningTraversalSystem {

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    public enum CrossingResult {

        ALLOWED,
        BLOCKED,
        LEGACY
    }

    public OpeningTraversalComponent getTask(Entity entity) {

        MovementComponent movement = entity
                .getComponent(MovementComponent.class)
                .orElse(null);

        OpeningTraversalComponent task = entity
                .getComponent(OpeningTraversalComponent.class)
                .orElse(null);

        if (task != null
                && (movement == null
                || !movement.hasDestination()
                || !task.matchesDestination(
                        movement.getDestinationX(),
                        movement.getDestinationY()
                ))) {

            entity.removeComponent(
                    OpeningTraversalComponent.class
            );

            return null;
        }

        return task;
    }

    public CrossingResult check(
            WorldState world,
            Entity entity,
            double fromX,
            double fromY,
            double toX,
            double toY,
            long time
    ) {

        visibility.initialize(world);

        long from = visibility.buildingAt(fromX, fromY);
        long to = visibility.buildingAt(toX, toY);

        if (from == to) {

            return CrossingResult.ALLOWED;
        }

        boolean entering = from < 0;

        long buildingId = entering ? to : from;

        Entity building = world.getEntity(buildingId)
                .orElse(null);

        if (building == null) {

            return CrossingResult.LEGACY;
        }

        BuildingOpeningsComponent openings = building
                .getComponent(BuildingOpeningsComponent.class)
                .orElse(null);

        if (openings == null) {

            return CrossingResult.LEGACY;
        }

        OpeningTraversalComponent task = getTask(entity);

        if (task != null
                && task.getBuildingId() == buildingId
                && task.isEntering() == entering
                && task.isCrossing()
                && nearOpening(
                        task.getOpening(),
                        fromX, fromY,
                        toX, toY
                )) {

            return canCross(
                    world, entity, building, task, time
            )
                    ? CrossingResult.ALLOWED
                    : CrossingResult.BLOCKED;
        }

        MovementComponent movement = entity
                .getComponent(MovementComponent.class)
                .orElseThrow();

        OpeningTraversalComponent chosen = choose(
                world, entity, building,
                openings, entering,
                new Point(fromX, fromY),
                movement
        );

        if (chosen == null) {

            movement.clearDestination();

            entity.removeComponent(
                    OpeningTraversalComponent.class
            );

        } else {

            entity.addComponent(chosen);
        }

        entity.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);

        return CrossingResult.BLOCKED;
    }

    private boolean nearOpening(
            BuildingOpening opening,
            double ax,
            double ay,
            double bx,
            double by
    ) {

        double dx = bx - ax;
        double dy = by - ay;

        double length = dx * dx + dy * dy;

        if (length <= 0) {
            return false;
        }

        double t = (
                (opening.getX() - ax) * dx
                + (opening.getY() - ay) * dy
        ) / length;

        t = Math.max(0, Math.min(1, t));

        return opening.distanceTo(
                ax + t * dx,
                ay + t * dy
        ) <= 0.20;
    }

    private OpeningTraversalComponent choose(
            WorldState world,
            Entity entity,
            Entity building,
            BuildingOpeningsComponent openings,
            boolean entering,
            Point start,
            MovementComponent movement
    ) {

        boolean human = StaminaModel.appliesTo(entity);

        OpeningTraversalComponent best = null;

        double bestCost = Double.POSITIVE_INFINITY;

        for (BuildingOpening opening : openings.getOpenings()) {

            if (human
                    && !opening.getType().isDoor()
                    && !opening.isPassable()) {

                continue;
            }

            Point approachPoint = entering
                    ? new Point(
                            opening.getOutsideX(),
                            opening.getOutsideY()
                    )
                    : new Point(
                            opening.getInsideX(),
                            opening.getInsideY()
                    );

            List<Point> approach = entering
                    ? exteriorRoute(
                            world, building,
                            start, approachPoint
                    )
                    : List.of(approachPoint);

            if (approach.isEmpty()) {
                continue;
            }

            double cost = routeLength(start, approach);

            if (human && opening.isBarricaded()) {

                cost += 10000
                        + opening.getBarricadeDurability();

            } else if (!human && !opening.isPassable()) {

                cost += 0.10 * (
                        opening.getIntegrity()
                        + opening.getBarricadeDurability()
                );
            }

            if (cost < bestCost) {

                bestCost = cost;

                best = new OpeningTraversalComponent(
                        building.getId(),
                        opening,
                        entering,
                        movement.getDestinationX(),
                        movement.getDestinationY(),
                        approach
                );
            }
        }

        return best;
    }

    private boolean canCross(
            WorldState world,
            Entity entity,
            Entity building,
            OpeningTraversalComponent task,
            long time
    ) {

        BuildingOpening opening = task.getOpening();

        if (opening.isPassable()) {

            return true;
        }

        ZombieComponent zombie = entity
                .getComponent(ZombieComponent.class)
                .orElse(null);

        if (zombie != null && zombie.isActive()) {

            entity.addComponent(
                    new BarricadePressureComponent(
                            building.getId(), time
                    )
            );

            if (time >= zombie.getNextAttackTime()) {

                ZombieVariant variant = entity
                        .getComponent(ZombieVariantComponent.class)
                        .map(ZombieVariantComponent::variant)
                        .orElse(ZombieVariant.WALKER);

                opening.damage(variant.getAttackDamage());

                zombie.setNextAttackTime(
                        time + variant.getAttackCooldown()
                );

                if (opening.isPassable()) {

                    System.out.println(
                            "Building #" + building.getId()
                            + " | Opening #" + opening.getId()
                            + " breached by zombie #"
                            + entity.getId()
                    );
                }
            }

            return false;
        }

        if (!StaminaModel.appliesTo(entity)) {

            return false;
        }

        if (!opening.isBarricaded()) {

            if (opening.getType().isDoor()) {

                opening.setOpen(true);

                return true;
            }

            return false;
        }

        // Retain the internal outbreak containment rule.
        if (containsZombie(world, building.getId())) {

            return false;
        }

        boolean fleeing = entity
                .getComponent(ThreatComponent.class)
                .map(ThreatComponent::isActivelyFleeing)
                .orElse(false);

        boolean fighting = entity
                .getComponent(CombatComponent.class)
                .map(CombatComponent::isFighting)
                .orElse(false);

        if (fleeing || fighting) {

            return false;
        }

        boolean ownShelter = entity
                .getComponent(ResidenceComponent.class)
                .map(residence ->
                        residence.getPreferredShelterId()
                                .orElse(-1)
                                == building.getId())
                .orElse(false);

        if (task.isEntering() && !ownShelter) {

            entity.getComponent(MovementComponent.class)
                    .ifPresent(MovementComponent::clearDestination);

            entity.removeComponent(
                    OpeningTraversalComponent.class
            );

            return false;
        }

        boolean alreadyWorked = building
                .getComponent(BarricadeDismantlingComponent.class)
                .map(work -> work.simulationTime() == time)
                .orElse(false);

        if (!alreadyWorked) {

            opening.damageBarricade(1);

            building.addComponent(
                    new BarricadeDismantlingComponent(time)
            );
        }

        return false;
    }

    private boolean containsZombie(
            WorldState world,
            long buildingId
    ) {

        for (Entity entity : world.getEntities()) {

            if (!entity.getComponent(ZombieComponent.class)
                    .map(ZombieComponent::isActive)
                    .orElse(false)) {

                continue;
            }

            PositionComponent position = entity
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (position != null
                    && visibility.buildingAt(
                            position.x(), position.y()
                    ) == buildingId) {

                return true;
            }
        }

        return false;
    }

    // Small local navigation graph around the building.
    // The global A* route remains responsible for travel
    // between buildings.

    private List<Point> exteriorRoute(
            WorldState world,
            Entity building,
            Point start,
            Point goal
    ) {

        PositionComponent p = building
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent b = building
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        double minX = p.x();
        double minY = p.y();
        double maxX = minX + b.width();
        double maxY = minY + b.height();

        double margin = 0.85;

        List<Point> nodes = List.of(
                start,
                goal,
                new Point(minX - margin, minY - margin),
                new Point(maxX + margin, minY - margin),
                new Point(maxX + margin, maxY + margin),
                new Point(minX - margin, maxY + margin)
        );

        int n = nodes.size();

        double[] distance = new double[n];
        int[] previous = new int[n];
        boolean[] visited = new boolean[n];

        Arrays.fill(distance, Double.POSITIVE_INFINITY);
        Arrays.fill(previous, -1);

        distance[0] = 0;

        for (int iteration = 0; iteration < n; iteration++) {

            int current = -1;

            for (int i = 0; i < n; i++) {

                if (!visited[i]
                        && (current < 0
                        || distance[i] < distance[current])) {

                    current = i;
                }
            }

            if (current < 0
                    || !Double.isFinite(distance[current])) {

                break;
            }

            if (current == 1) {
                break;
            }

            visited[current] = true;

            for (int next = 0; next < n; next++) {

                if (next == current || visited[next]) {
                    continue;
                }

                Point a = nodes.get(current);
                Point z = nodes.get(next);

                if (intersectsInterior(
                        a, z, minX, minY, maxX, maxY
                )) {

                    continue;
                }

                if (!DirectNavigation.canTravel(
                        world.getTileMap(),
                        a.x(), a.y(),
                        z.x(), z.y()
                )) {

                    continue;
                }

                double candidate = distance[current]
                        + Math.hypot(
                                z.x() - a.x(),
                                z.y() - a.y()
                        );

                if (candidate < distance[next]) {

                    distance[next] = candidate;
                    previous[next] = current;
                }
            }
        }

        if (!Double.isFinite(distance[1])) {

            return List.of();
        }

        List<Point> route = new ArrayList<>();

        for (int i = 1; i > 0; i = previous[i]) {

            route.add(nodes.get(i));
        }

        Collections.reverse(route);

        return route;
    }

    private boolean intersectsInterior(
            Point a,
            Point b,
            double minX,
            double minY,
            double maxX,
            double maxY
    ) {

        double dx = b.x() - a.x();
        double dy = b.y() - a.y();

        double low = 0;
        double high = 1;

        double[] origins = {a.x(), a.y()};
        double[] deltas = {dx, dy};

        double[] minimums = {
                minX + 0.0001,
                minY + 0.0001
        };

        double[] maximums = {
                maxX - 0.0001,
                maxY - 0.0001
        };

        for (int i = 0; i < 2; i++) {

            if (Math.abs(deltas[i]) < 0.000001) {

                if (origins[i] < minimums[i]
                        || origins[i] > maximums[i]) {

                    return false;
                }

                continue;
            }

            double first =
                    (minimums[i] - origins[i]) / deltas[i];

            double last =
                    (maximums[i] - origins[i]) / deltas[i];

            low = Math.max(
                    low, Math.min(first, last)
            );

            high = Math.min(
                    high, Math.max(first, last)
            );

            if (low > high) {

                return false;
            }
        }

        return true;
    }

    private double routeLength(
            Point start,
            List<Point> route
    ) {

        double result = 0;

        Point previous = start;

        for (Point point : route) {

            result += Math.hypot(
                    point.x() - previous.x(),
                    point.y() - previous.y()
            );

            previous = point;
        }

        return result;
    }
}
