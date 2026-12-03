package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.navigation.DirectNavigation;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.world.WorldState;

final class BiteIsolationSystem {

    private static final double DISTANCE = 45;
    private static final double ARRIVAL_RADIUS = 2;

    private final BuildingVisibility visibility = new BuildingVisibility();

    void observeOwnWounds(Entity human, long time) {
        HealthComponent health = human.getComponent(HealthComponent.class).orElseThrow();

        for (var wound : health.getWounds().reversed()) {
            if (time - wound.time() >= BiteIsolationComponent.PRECAUTION_SECONDS) {
                return;
            }

            if (wound.type() == HealthComponent.WoundType.BITE) {
                var precaution = human.getComponent(BiteIsolationComponent.class).orElse(null);
                if (precaution == null) {
                    human.addComponent(new BiteIsolationComponent(wound.time()));
                } else {
                    precaution.observeBite(wound.time());
                }
                return;
            }
        }
    }

    boolean isolate(WorldState world, Entity human, PositionComponent position,
                    MovementComponent movement, NavigationComponent navigation,
                    ActivityComponent activity, ThreatComponent threat, long time) {
        var precaution = human.getComponent(BiteIsolationComponent.class).orElseThrow();
        var destination = precaution.getDestination();
        boolean starting = activity.getIntendedActivity() != ActivityType.ISOLATING;
        if (destination != null && !starting && !movement.hasDestination()
                && Math.hypot(position.x() - destination.x(), position.y() - destination.y()) > ARRIVAL_RADIUS) {
            precaution.defer(time);
            return false;
        }

        if (destination == null || threat != null
                && threat.isDangerous(destination.x(), destination.y(), time)) {
            destination = chooseLocation(world, position, threat, time);
            if (destination == null) {
                precaution.defer(time);
                return false;
            }
            precaution.setDestination(destination);
        }

        boolean arrived = Math.hypot(position.x() - destination.x(), position.y() - destination.y())
                <= ARRIVAL_RADIUS;
        if (arrived) {
            movement.clearDestination();
            navigation.clear();
        } else if (starting || !movement.hasDestination()
                || movement.getDestinationX() != destination.x()
                || movement.getDestinationY() != destination.y()) {
            navigation.clear();
            movement.setDestination(destination.x(), destination.y());
        }

        activity.setIntendedActivity(ActivityType.ISOLATING);
        activity.setCurrentActivity(ActivityType.ISOLATING);
        return true;
    }

    private PositionComponent chooseLocation(WorldState world, PositionComponent position,
                                             ThreatComponent threat, long time) {
        visibility.initialize(world);
        var map = world.getTileMap();

        for (int direction = 0; direction < 8; direction++) {
            double angle = Math.PI / 4 * direction;
            double x = position.x() + Math.cos(angle) * DISTANCE;
            double y = position.y() + Math.sin(angle) * DISTANCE;
            if (visibility.buildingAt(x, y) < 0
                    && (threat == null || !threat.isDangerous(x, y, time))
                    && DirectNavigation.canTravel(map, position.x(), position.y(), x, y)) {
                return new PositionComponent(x, y);
            }
        }
        return null;
    }
}
