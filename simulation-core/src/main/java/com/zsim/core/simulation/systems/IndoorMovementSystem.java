package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.world.WorldState;

import java.util.List;
import java.util.OptionalLong;
import java.util.Random;

public final class IndoorMovementSystem {

    private static final double SPEED_MULTIPLIER = 0.45;

    public void update(
            WorldState world,
            List<Entity> humans,
            long time,
            double seconds
    ) {

        for (Entity human : humans) {
            updateHuman(world, human, time, seconds);
        }
    }

    private void updateHuman(
            WorldState world,
            Entity human,
            long time,
            double seconds
    ) {

        ActivityType current = human.getComponent(ActivityComponent.class)
                .map(ActivityComponent::getCurrentActivity).orElse(ActivityType.IDLE);
        if (current != ActivityType.WORKING
                && current != ActivityType.PREPARING
                && current != ActivityType.RECREATION) {
            reset(human);
            return;
        }

        HealthComponent health = human
                .getComponent(HealthComponent.class)
                .orElse(null);

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElse(null);

        HumanComponent identity = human
                .getComponent(HumanComponent.class)
                .orElse(null);

        if (health == null
                || !health.isAlive()
                || movement == null
                || identity == null
                || identity.age() < 3
                || movement.hasDestination()) {

            reset(human);
            return;
        }

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElseThrow();

        Entity building = findCurrentBuilding(
                world, human, position, current
        );

        if (building == null) {
            reset(human);
            return;
        }

        IndoorMovementComponent indoor = human
                .getComponent(IndoorMovementComponent.class)
                .orElseGet(() -> {

                    var created =
                            new IndoorMovementComponent();

                    human.addComponent(created);
                    return created;
                });

        PositionComponent origin = building
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        if (indoor.getBuildingId() != building.getId()
                || time >= indoor.getNextDecisionTime()) {

            chooseTarget(
                    building,
                    origin,
                    structure,
                    indoor,
                    movement.getRandom(),
                    time
            );
        }

        double dx = indoor.getTargetX() - position.x();
        double dy = indoor.getTargetY() - position.y();

        double distance = Math.hypot(dx, dy);

        if (distance < 0.01) {
            return;
        }

        double speed = movement.getSpeed()
                * SPEED_MULTIPLIER;

        double step = Math.min(
                distance,
                Math.min(
                        speed * seconds,
                        world.getTileMap().getTileSize() / 4
                )
        );

        double nextX = position.x()
                + dx / distance * step;

        double nextY = position.y()
                + dy / distance * step;

        PositionComponent next =
                new PositionComponent(nextX, nextY);

        if (!isInside(next, origin, structure)) {
            indoor.reset();
            return;
        }

        var map = world.getTileMap();

        int tileX = (int) Math.floor(
                nextX / map.getTileSize()
        );

        int tileY = (int) Math.floor(
                nextY / map.getTileSize()
        );

        if (!map.isInside(tileX, tileY)
                || !map.getTerrain(tileX, tileY).isWalkable()) {

            indoor.reset();
            return;
        }

        human.addComponent(next);
    }

    private void chooseTarget(
            Entity building,
            PositionComponent origin,
            BuildingComponent structure,
            IndoorMovementComponent indoor,
            Random random,
            long time
    ) {

        double marginX = Math.min(
                0.5, structure.width() / 4
        );

        double marginY = Math.min(
                0.5, structure.height() / 4
        );

        double x = origin.x() + marginX
                + random.nextDouble()
                * (structure.width() - 2 * marginX);

        double y = origin.y() + marginY
                + random.nextDouble()
                * (structure.height() - 2 * marginY);

        // Choose another location after 2-5 minutes.
        long nextDecision = time + 120
                + random.nextInt(181);

        indoor.setTarget(
                building.getId(),
                x,
                y,
                nextDecision
        );
    }

    private Entity findCurrentBuilding(
            WorldState world,
            Entity human,
            PositionComponent position,
            ActivityType activity
    ) {

        if (activity == ActivityType.WORKING) {

            OptionalLong workplace = human
                    .getComponent(OccupationComponent.class)
                    .map(OccupationComponent::getWorkplaceId)
                    .orElse(OptionalLong.empty());

            return findBuilding(
                    world, workplace, position
            );
        }

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElse(null);

        if (residence == null) {
            return null;
        }

        Entity shelter = findBuilding(
                world,
                residence.getTemporaryShelterId(),
                position
        );

        if (shelter != null) {
            return shelter;
        }

        return findBuilding(
                world,
                residence.getCurrentBuildingId(),
                position
        );
    }

    private Entity findBuilding(
            WorldState world,
            OptionalLong id,
            PositionComponent position
    ) {

        if (id.isEmpty()) {
            return null;
        }

        Entity entity = world
                .getEntity(id.getAsLong())
                .orElse(null);

        if (entity == null) {
            return null;
        }

        PositionComponent origin = entity
                .getComponent(PositionComponent.class)
                .orElse(null);

        BuildingComponent structure = entity
                .getComponent(BuildingComponent.class)
                .orElse(null);

        boolean usable = entity
                .getComponent(StructuralIntegrityComponent.class)
                .map(integrity ->
                        integrity.getIntegrity() >= 40)
                .orElse(false);

        if (!usable
                || origin == null
                || structure == null) {

            return null;
        }

        return isInside(position, origin, structure)
                ? entity
                : null;
    }

    private boolean isInside(
            PositionComponent position,
            PositionComponent origin,
            BuildingComponent structure
    ) {

        return position.x() >= origin.x()
                && position.x() <
                        origin.x() + structure.width()
                && position.y() >= origin.y()
                && position.y() <
                        origin.y() + structure.height();
    }

    private void reset(Entity human) {

        human.getComponent(IndoorMovementComponent.class)
                .ifPresent(IndoorMovementComponent::reset);
    }
}
