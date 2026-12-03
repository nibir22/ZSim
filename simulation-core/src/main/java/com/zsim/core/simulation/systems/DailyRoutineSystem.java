package com.zsim.core.simulation.systems;

import com.zsim.core.ai.LeisureUtilityAI;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.world.WorldState;

import java.util.List;
import java.util.OptionalLong;

public final class DailyRoutineSystem {

    private final LeisureUtilityAI leisureAI =
            new LeisureUtilityAI();

    public void update(
            WorldState world,
            List<Entity> humans,
            long simulationTime
    ) {

        int minuteOfDay = (int) (
                (simulationTime / 60) % 1440
        );

        for (Entity human : humans) {

            updateHuman(
                    world,
                    human,
                    minuteOfDay,
                    simulationTime
            );
        }
    }

    private void updateHuman(
            WorldState world,
            Entity human,
            int minuteOfDay,
            long simulationTime
    ) {

        ScheduleComponent schedule = human
                .getComponent(ScheduleComponent.class)
                .orElse(null);

        ActivityComponent activity = human
                .getComponent(ActivityComponent.class)
                .orElse(null);

        HealthComponent health = human
                .getComponent(HealthComponent.class)
                .orElse(null);

        if (schedule == null
                || activity == null
                || health == null) {

            return;
        }

        if (!health.isAlive()) {

            stopMovement(human);
            resetLeisure(human);

            activity.setCurrentActivity(
                    ActivityType.IDLE
            );

            activity.setIntendedActivity(
                    ActivityType.IDLE
            );

            return;
        }

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElse(null);

        OccupationComponent occupation = human
                .getComponent(OccupationComponent.class)
                .orElse(null);

        if (residence == null || occupation == null) {
            return;
        }

        ActivityType intended =
                schedule.getActivity(minuteOfDay);

        OptionalLong destinationId;

        if (intended == ActivityType.WORKING) {

            destinationId = occupation.getWorkplaceId();

            if (resolveUsableBuilding(
                    world, destinationId
            ) == null) {

                intended = ActivityType.RECREATION;

                destinationId =
                        residence.getPreferredShelterId();
            }

        } else {

            destinationId =
                    residence.getPreferredShelterId();
        }

        activity.setIntendedActivity(intended);

        Entity destination = resolveUsableBuilding(
                world, destinationId
        );

        if (destination == null
                && residence.hasTemporaryShelter()
                && intended != ActivityType.WORKING) {

            destination = resolveUsableBuilding(
                    world,
                    residence.getCurrentBuildingId()
            );
        }

        if (destination == null) {

            stopMovement(human);
            resetLeisure(human);

            activity.setCurrentActivity(
                    ActivityType.SEEKING_SHELTER
            );

            return;
        }

        int age = human
                .getComponent(HumanComponent.class)
                .orElseThrow()
                .age();

        if (intended == ActivityType.RECREATION
                && age >= 13
                && human.hasComponent(NeedsComponent.class)
                && human.hasComponent(PersonalityComponent.class)) {

            boolean handled = updateLeisure(
                    world,
                    human,
                    destination,
                    activity,
                    simulationTime
            );

            if (handled) {
                return;
            }

        } else {

            resetLeisure(human);
        }

        travelToBuilding(
                human,
                destination,
                activity,
                intended
        );
    }

    private boolean updateLeisure(
            WorldState world,
            Entity human,
            Entity home,
            ActivityComponent activity,
            long simulationTime
    ) {

        LeisureComponent leisure = human
                .getComponent(LeisureComponent.class)
                .orElseGet(() -> {

                    LeisureComponent created =
                            new LeisureComponent();

                    human.addComponent(created);

                    return created;
                });

        PositionComponent homePosition = home
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent homeBuilding = home
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        PositionComponent homeCenter =
                new PositionComponent(
                        homePosition.x()
                                + homeBuilding.width() / 2,
                        homePosition.y()
                                + homeBuilding.height() / 2
                );

        boolean interrupted =
                leisure.getChoice()
                        == LeisureComponent.Choice.EXPLORE
                && leisureAI.shouldInterruptExploration(
                        human
                );

        if (interrupted) {

            leisure.restAtHome(
                    simulationTime + 30 * 60L
            );
        }

        if (simulationTime >= leisure.getNextDecisionTime()) {

            leisureAI.decide(
                    human,
                    leisure,
                    homeCenter,
                    world.getTileMap(),
                    simulationTime
            );
        }

        if (leisure.getChoice()
                == LeisureComponent.Choice.REST_AT_HOME) {

            // Let the ordinary routine return the agent home.
            return false;
        }

        double targetX = leisure.getTargetX();
        double targetY = leisure.getTargetY();

        // Cancel exploration around a previous home if
        // the agent has relocated far away.
        if (Math.hypot(
                targetX - homeCenter.x(),
                targetY - homeCenter.y()
        ) > 201) {

            leisure.restAtHome(
                    simulationTime + 30 * 60L
            );

            return false;
        }

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElseThrow();

        double distance = Math.hypot(
                position.x() - targetX,
                position.y() - targetY
        );

        activity.setIntendedActivity(
                ActivityType.RECREATION
        );

        if (distance <= 1.0) {

            stopMovement(human);

            activity.setCurrentActivity(
                    ActivityType.RECREATION
            );

        } else {

            assignDestination(
                    human,
                    targetX,
                    targetY
            );

            activity.setCurrentActivity(
                    ActivityType.TRAVELLING
            );
        }

        return true;
    }

    private void travelToBuilding(
            Entity human,
            Entity destination,
            ActivityComponent activity,
            ActivityType intended
    ) {

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElseThrow();

        PositionComponent buildingPosition = destination
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent building = destination
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        if (isInside(position, buildingPosition, building)) {

            stopMovement(human);

            activity.setCurrentActivity(intended);

            return;
        }

        int age = human
                .getComponent(HumanComponent.class)
                .orElseThrow()
                .age();

        if (age < 3) {

            stopMovement(human);

            activity.setCurrentActivity(
                    ActivityType.IDLE
            );

            return;
        }

        double targetX = buildingPosition.x()
                + building.width() / 2;

        double targetY = buildingPosition.y()
                + building.height() / 2;

        assignDestination(
                human,
                targetX,
                targetY
        );

        activity.setCurrentActivity(
                ActivityType.TRAVELLING
        );
    }

    private void assignDestination(
            Entity human,
            double targetX,
            double targetY
    ) {

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElseThrow();

        NavigationComponent navigation = human
                .getComponent(NavigationComponent.class)
                .orElseThrow();

        boolean changed =
                !movement.hasDestination()
                || Math.abs(
                        movement.getDestinationX() - targetX
                ) > 0.01
                || Math.abs(
                        movement.getDestinationY() - targetY
                ) > 0.01;

        if (changed) {

            navigation.clear();

            movement.setDestination(
                    targetX,
                    targetY
            );
        }
    }

    private Entity resolveUsableBuilding(
            WorldState world,
            OptionalLong buildingId
    ) {

        if (buildingId.isEmpty()) {
            return null;
        }

        Entity building = world
                .getEntity(buildingId.getAsLong())
                .orElse(null);

        if (building == null
                || !building.hasComponent(BuildingComponent.class)
                || !building.hasComponent(PositionComponent.class)) {

            return null;
        }

        boolean usable = building
                .getComponent(StructuralIntegrityComponent.class)
                .map(integrity ->
                        integrity.getIntegrity() >= 40)
                .orElse(false);

        return usable ? building : null;
    }

    private boolean isInside(
            PositionComponent position,
            PositionComponent buildingPosition,
            BuildingComponent building
    ) {

        return position.x() >= buildingPosition.x()
                && position.x() <
                        buildingPosition.x() + building.width()
                && position.y() >= buildingPosition.y()
                && position.y() <
                        buildingPosition.y() + building.height();
    }

    private void resetLeisure(Entity human) {

        human.getComponent(LeisureComponent.class)
                .ifPresent(LeisureComponent::reset);
    }

    private void stopMovement(Entity human) {

        human.getComponent(MovementComponent.class)
                .ifPresent(
                        MovementComponent::clearDestination
                );

        human.getComponent(NavigationComponent.class)
                .ifPresent(
                        NavigationComponent::clear
                );
    }
}
