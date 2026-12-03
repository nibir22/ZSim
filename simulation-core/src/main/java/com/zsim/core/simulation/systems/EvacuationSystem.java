package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.residence.ResidenceSystem;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.survival.SupplyAssessment;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.definitions.EvacuationExit;

import java.util.Comparator;
import java.util.List;

public final class EvacuationSystem {

    public static EvacuationExit chooseExit(WorldState world, Entity human, long time) {
        if (world.getEvacuationExits().isEmpty()
                || !human.hasComponent(OutbreakAwarenessComponent.class)
                || human.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(0) < 18) {
            return null;
        }
        PositionComponent from = human.getComponent(PositionComponent.class).orElse(null);
        ThreatComponent threat = human.getComponent(ThreatComponent.class).orElse(null);
        if (from == null || threat == null || threat.isActivelyFleeing()) {
            return null;
        }

        EvacuationOrder order = human.getComponent(EvacuationOrder.class).orElse(null);
        ActivityType activity = human.getComponent(ActivityComponent.class)
                .map(ActivityComponent::getIntendedActivity).orElse(ActivityType.IDLE);
        if (order != null && activity == ActivityType.FOLLOWING_FAMILY) {
            return null;
        }
        if (order != null && canReach(world, from, order.exit(), threat, time)) {
            return order.exit();
        }

        Entity home = SupplyAssessment.shelter(world, human);
        PositionComponent shelter = home == null ? null : home.getComponent(PositionComponent.class).orElse(null);
        PositionComponent threatenedPlace = shelter == null ? from : shelter;
        if (!threat.isDangerous(threatenedPlace.x(), threatenedPlace.y(), time)) {
            return null;
        }
        return world.getEvacuationExits().stream()
                .filter(exit -> canReach(world, from, exit, threat, time))
                .min(Comparator.comparingDouble(exit -> {
                    PositionComponent destination = exit.position(world.getTileMap());
                    return Math.hypot(destination.x() - from.x(), destination.y() - from.y());
                }))
                .orElse(null);
    }

    private static boolean canReach(WorldState world, PositionComponent from, EvacuationExit exit,
                                    ThreatComponent threat, long time) {
        var map = world.getTileMap();
        var tile = new GridPoint((int) Math.floor(from.x() / map.getTileSize()),
                (int) Math.floor(from.y() / map.getTileSize()));
        PositionComponent destination = exit.position(map);
        return (threat == null || !threat.isDangerous(destination.x(), destination.y(), time))
                && map.isInside(tile.x(), tile.y())
                && (map.areConnected(tile.x(), tile.y(), exit.tileX(), exit.tileY())
                        || world.hasFerryConnection(tile, exit.tile()));
    }

    public static void begin(WorldState world, Entity human, EvacuationExit exit) {
        var movement = human.getComponent(MovementComponent.class).orElseThrow();
        var navigation = human.getComponent(NavigationComponent.class).orElseThrow();
        PositionComponent target = exit.position(world.getTileMap());
        if (!movement.hasDestination()
                || movement.getDestinationX() != target.x() || movement.getDestinationY() != target.y()) {
            navigation.clear();
            movement.setDestination(target.x(), target.y());
        }
        human.addComponent(new EvacuationOrder(exit));
    }

    public boolean recordDepartures(WorldState world, List<Entity> population, long time, EventChronicle chronicle) {
        if (world.getEvacuationExits().isEmpty()) {
            return false;
        }
        boolean changed = false;
        for (Entity human : population) {
            EvacuationOrder order = human.getComponent(EvacuationOrder.class).orElse(null);
            if (order == null || human.hasComponent(DrivingComponent.class) || human.hasComponent(FerryPassenger.class)
                    || human.hasComponent(RoadPassenger.class)
                    || human.hasComponent(ZombieComponent.class)
                    || !human.getComponent(HealthComponent.class).map(HealthComponent::isAlive).orElse(false)) {
                continue;
            }

            ActivityComponent activity = human.getComponent(ActivityComponent.class).orElseThrow();
            ActivityType intended = activity.getIntendedActivity();
            if (intended != ActivityType.EVACUATING && intended != ActivityType.FOLLOWING_FAMILY) {
                continue;
            }
            PositionComponent from = human.getComponent(PositionComponent.class).orElse(null);
            PositionComponent exit = order.exit().position(world.getTileMap());
            if (from == null || Math.hypot(from.x() - exit.x(), from.y() - exit.y()) > 2
                    || human.getComponent(ThreatComponent.class)
                            .map(threat -> threat.isDangerous(exit.x(), exit.y(), time)).orElse(false)) {
                continue;
            }

            var residence = new ResidenceSystem(world);
            residence.releaseTemporaryShelter(human.getId());
            residence.abandonResidence(human.getId(), time, "Evacuated the county");
            human.getComponent(OccupationComponent.class).ifPresent(occupation ->
                    occupation.getWorkplaceId().ifPresent(workplace -> world.getEntity(workplace)
                            .flatMap(site -> site.getComponent(WorkplaceComponent.class))
                            .ifPresent(staff -> staff.removeEmployee(human.getId()))));
            human.getComponent(MovementComponent.class).ifPresent(MovementComponent::clearDestination);
            human.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
            activity.setCurrentActivity(ActivityType.IDLE);
            activity.setIntendedActivity(ActivityType.IDLE);
            human.removeComponent(EvacuationOrder.class);
            human.addComponent(new EvacuatedComponent(time, order.exit().name()));
            chronicle.publish(world, time, EventCategory.LIFE, EventImportance.IMPORTANT,
                    human.getComponent(HumanComponent.class).orElseThrow().getFullName()
                            + " escaped the county through the " + order.exit().name() + ".",
                    human.getId());
            world.archiveEvacuee(human);
            changed = true;
        }
        return changed;
    }
}
