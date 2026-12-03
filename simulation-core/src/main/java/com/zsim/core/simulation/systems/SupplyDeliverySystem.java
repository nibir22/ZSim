package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.navigation.Pathfinder;
import com.zsim.core.navigation.NavigationProfile;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.survival.SupplyAssessment;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import java.util.List;

public final class SupplyDeliverySystem {

    private final Pathfinder pathfinder =
            new Pathfinder();

    public boolean update(
            WorldState world,
            Entity human,
            long time
    ) {

        SupplyDeliveryComponent delivery = human
                .getComponent(SupplyDeliveryComponent.class)
                .orElse(null);

        if (delivery == null || !delivery.hasDelivery()) {
            return false;
        }

        Entity shelter = SupplyAssessment.shelter(
                world, human
        );

        if (shelter == null
                || shelter.getId() != delivery.getDestinationId()) {

            delivery.cancel();

            return false;
        }

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElseThrow();

        PositionComponent origin = shelter
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent building = shelter
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        double x = origin.x() + building.width() / 2;
        double y = origin.y() + building.height() / 2;

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        if (threat != null
                && threat.isDangerous(x, y, time)) {

            delivery.cancel();

            stop(human);

            return false;
        }

        if (SupplyAssessment.inside(position, shelter)) {

            deposit(human, shelter, delivery);

            stop(human);

            setActivity(human, ActivityType.IDLE);

            return false;
        }

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElseThrow();

        NavigationComponent navigation = human
                .getComponent(NavigationComponent.class)
                .orElseThrow();

        boolean alreadyReturning =
                movement.hasDestination()
                && Math.hypot(
                        movement.getDestinationX() - x,
                        movement.getDestinationY() - y
                ) < 0.01;

        if (alreadyReturning) {

            setActivity(human, ActivityType.TRAVELLING);

            return true;
        }

        TileMap map = world.getTileMap();

        GridPoint start = tile(
                map, position.x(), position.y()
        );

        GridPoint goal = tile(map, x, y);

        List<GridPoint> path = pathfinder.findPath(
                map,
                start,
                goal,
                NavigationProfile.SURVIVOR,
                point -> {

                    if (threat == null
                            || point.equals(start)) {

                        return true;
                    }

                    double px = (point.x() + 0.5)
                            * map.getTileSize();

                    double py = (point.y() + 0.5)
                            * map.getTileSize();

                    return !threat.isDangerous(px, py, time);
                }
        );

        if (path.isEmpty() && !start.equals(goal)) {

            delivery.cancel();

            stop(human);

            return false;
        }

        navigation.clear();

        if (!path.isEmpty()) {

            navigation.setPath(
                    path.getFirst().equals(start)
                            ? path.subList(1, path.size())
                            : path
            );
        }

        movement.setDestination(x, y);

        setActivity(human, ActivityType.TRAVELLING);

        return true;
    }

    private void deposit(
            Entity human,
            Entity shelter,
            SupplyDeliveryComponent delivery
    ) {

        InventoryComponent personal = human
                .getComponent(InventoryComponent.class)
                .orElseThrow();

        InventoryComponent storage = shelter
                .getComponent(InventoryComponent.class)
                .orElse(null);

        if (storage == null) {

            delivery.cancel();

            return;
        }

        for (var entry : delivery.getPending().entrySet()) {

            ResourceType resource = entry.getKey();

            int reserve = switch (resource) {

                case FOOD -> 1;
                case WATER -> 2;

                default -> 0;
            };

            int available = Math.max(
                    0,
                    personal.getAmount(resource) - reserve
            );

            int amount = personal.remove(
                    resource,
                    Math.min(
                            available,
                            entry.getValue()
                    )
            );

            if (amount > 0) {

                storage.add(resource, amount);

                delivery.recordDelivered(resource, amount);

                System.out.println(
                        "Agent #" + human.getId()
                        + " delivered " + amount
                        + " " + resource
                        + " to shelter #"
                        + shelter.getId()
                );
            }
        }

        delivery.complete();
    }

    private GridPoint tile(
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
            Entity human,
            ActivityType activity
    ) {

        human.getComponent(ActivityComponent.class)
                .ifPresent(component -> {

                    component.setCurrentActivity(activity);

                    component.setIntendedActivity(activity);
                });
    }

    private void stop(Entity human) {

        human.getComponent(MovementComponent.class)
                .ifPresent(MovementComponent::clearDestination);

        human.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);
    }
}
