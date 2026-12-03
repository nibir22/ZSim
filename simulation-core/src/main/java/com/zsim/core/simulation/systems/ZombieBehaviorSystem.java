package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.navigation.DirectNavigation;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.navigation.Pathfinder;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.sound.*;
import com.zsim.core.spatial.SpatialIndex;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.zombie.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class ZombieBehaviorSystem {

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    private final SpatialIndex humansNearby =
            new SpatialIndex(40);

    private final SoundField soundField =
            new SoundField();

    private final Pathfinder pathfinder =
            new Pathfinder();

    private final DeathSystem deathSystem =
            new DeathSystem();

    private final List<SoundEvent> externalSounds =
            new ArrayList<>();

    public void emitSound(SoundEvent event) {

        externalSounds.add(event);
    }

    public void update(
            WorldState world,
            List<Entity> humans,
            InfectionSystem infectionSystem,
            long time
    ) {

        updateInternal(
                world, humans, infectionSystem, time, false
        );
    }

    // Retained for compatibility with existing tests.
    public void updateAlphas(
            WorldState world,
            List<Entity> humans,
            InfectionSystem infectionSystem,
            long time
    ) {

        updateInternal(
                world, humans, infectionSystem, time, true
        );
    }

    private void updateInternal(
            WorldState world,
            List<Entity> humans,
            InfectionSystem infectionSystem,
            long time,
            boolean alphaOnly
    ) {

        externalSounds.removeIf(event -> !event.isActive(time));
        boolean perceptionReady = false;

        for (Entity entity : humans) {

            ZombieComponent zombie = entity
                    .getComponent(ZombieComponent.class)
                    .orElse(null);

            if (zombie == null || !zombie.isActive()) {
                continue;
            }

            if (alphaOnly
                    && variant(entity) != ZombieVariant.ALPHA) {

                continue;
            }

            if (!perceptionReady) {
                visibility.initialize(world);
                rebuildPerception(humans, time);
                perceptionReady = true;
            }

            updateZombie(
                    world,
                    entity,
                    zombie,
                    infectionSystem,
                    time
            );
        }
    }

    private void rebuildPerception(
            List<Entity> humans,
            long time
    ) {

        humansNearby.clear();
        soundField.clear();

        for (SoundEvent event : externalSounds) {

            soundField.add(event);
        }

        for (Entity human : humans) {

            if (!isLiving(human)) {
                continue;
            }

            humansNearby.insert(human);

            PositionComponent position = human
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            MovementComponent movement = human
                    .getComponent(MovementComponent.class)
                    .orElse(null);

            if (position == null
                    || movement == null
                    || !movement.hasDestination()) {

                continue;
            }

            boolean running = human
                    .getComponent(ActivityComponent.class)
                    .map(activity ->
                            activity.getCurrentActivity()
                                    == ActivityType.FLEEING)
                    .orElse(false);

            running = running
                    && human.getComponent(StaminaComponent.class)
                        .map(StaminaComponent::canSprint)
                        .orElse(true);

            SoundType type = running
                    ? SoundType.RUNNING
                    : SoundType.FOOTSTEPS;

            soundField.add(
                    new SoundEvent(
                            human.getId(),
                            type,
                            position.x(),
                            position.y(),
                            time,
                            time + 10
                    )
            );
        }
    }

    private void updateZombie(
            WorldState world,
            Entity entity,
            ZombieComponent zombie,
            InfectionSystem infectionSystem,
            long time
    ) {

        PositionComponent position = entity
                .getComponent(PositionComponent.class)
                .orElse(null);

        MovementComponent movement = entity
                .getComponent(MovementComponent.class)
                .orElse(null);

        if (position == null || movement == null) {
            return;
        }

        ZombieMemoryComponent memory = entity
                .getComponent(ZombieMemoryComponent.class)
                .orElseGet(() -> {

                    var created = new ZombieMemoryComponent();

                    entity.addComponent(created);

                    return created;
                });

        Entity target = resolveTarget(
                world,
                zombie,
                position,
                variant(entity).getDetectionRadius()
        );

        // Priority 1: a directly visible living target.
        if (target != null) {

            PositionComponent targetPosition = target
                    .getComponent(PositionComponent.class)
                    .orElseThrow();

            memory.remember(
                    targetPosition.x(),
                    targetPosition.y(),
                    time
            );

            pursue(
                    world,
                    entity,
                    zombie,
                    target,
                    position,
                    targetPosition,
                    infectionSystem,
                    time
            );

            return;
        }

        boolean lostTarget =
                zombie.getTargetId() != null;

        zombie.setTargetId(null);

        // Priority 2: follow the last observed location
        // instead of tracking a hidden survivor.
        if (memory.hasMemory()) {

            boolean expired =
                    time - memory.getObservedTime()
                            >= ZombieBehaviorConfig.MEMORY_DURATION;

            boolean finishedSearching =
                    zombie.getState() == ZombieState.SEARCHING
                    && (time >= memory.getSearchUntil()
                    || (!movement.hasDestination()
                    && memory.getSearchAttempts()
                        >= ZombieBehaviorConfig.MAX_SEARCH_ATTEMPTS));

            if (!expired && !finishedSearching) {

                investigateMemory(
                        world,
                        entity,
                        zombie,
                        memory,
                        position,
                        lostTarget,
                        time
                );

                return;
            }

            memory.clear();

            stopMovement(entity);

            beginDormancy(entity, zombie, time);
        }

        // Priority 3: investigate a currently audible sound.
        SoundEvent sound = soundField.findStrongest(
                position.x(),
                position.y(),
                time,
                event -> audibleThroughWalls(position, event)
        );

        if (sound != null
                && sound.sourceId() != entity.getId()) {

            double distance = Math.hypot(
                    sound.x() - position.x(),
                    sound.y() - position.y()
            );

            // Do not repeatedly investigate a sound
            // located at our exact current position.
            if (distance >
                    ZombieBehaviorConfig.ARRIVAL_DISTANCE) {

                memory.remember(
                        sound.x(), sound.y(), time
                );

                zombie.setState(
                        ZombieState.INVESTIGATING
                );

                assignDestination(
                        world.getTileMap(),
                        entity,
                        zombie,
                        sound.x(),
                        sound.y(),
                        true,
                        time
                );

                return;
            }
        }

        if (leaveBuilding(world, entity, zombie, position, movement, time)) {
            return;
        }

        // Priority 4: ambient wandering and dormancy.
        updateAmbientBehavior(
                world,
                entity,
                zombie,
                position,
                time
        );
    }

    private Entity resolveTarget(
            WorldState world,
            ZombieComponent zombie,
            PositionComponent position,
            double radius
    ) {

        Long targetId = zombie.getTargetId();

        // Prefer an existing visible target instead of
        // switching between nearby humans every second.
        if (targetId != null) {

            Entity target = world
                    .getEntity(targetId)
                    .orElse(null);

            if (target != null && isLiving(target)) {

                PositionComponent targetPosition = target
                        .getComponent(PositionComponent.class)
                        .orElse(null);

                if (targetPosition != null
                        && Math.hypot(
                                targetPosition.x() - position.x(),
                                targetPosition.y() - position.y()
                        ) <= radius
                        && visibility.canSee(
                                position.x(),
                                position.y(),
                                targetPosition.x(),
                                targetPosition.y()
                        )) {

                    return target;
                }
            }
        }

        return humansNearby.findNearest(
                position.x(),
                position.y(),
                radius,
                candidate -> {

                    PositionComponent targetPosition =
                            candidate.getComponent(
                                    PositionComponent.class
                            ).orElseThrow();

                    return isLiving(candidate)
                            && visibility.canSee(
                                    position.x(),
                                    position.y(),
                                    targetPosition.x(),
                                    targetPosition.y()
                            );
                }
        );
    }

    private void pursue(
            WorldState world,
            Entity entity,
            ZombieComponent zombie,
            Entity target,
            PositionComponent position,
            PositionComponent targetPosition,
            InfectionSystem infectionSystem,
            long time
    ) {

        boolean changedTarget =
                zombie.getTargetId() == null
                || zombie.getTargetId() != target.getId();

        zombie.setTargetId(target.getId());

        double distance = Math.hypot(
                targetPosition.x() - position.x(),
                targetPosition.y() - position.y()
        );

        if (distance <= ZombieConfig.ATTACK_RANGE) {

            zombie.setState(ZombieState.ATTACKING);

            stopMovement(entity);

            if (time >= zombie.getNextAttackTime()) {

                zombie.setNextAttackTime(
                        time + variant(entity)
                                .getAttackCooldown()
                );

                attack(
                        world,
                        entity,
                        target,
                        infectionSystem,
                        time
                );
            }

            return;
        }

        boolean changedState =
                zombie.getState() != ZombieState.PURSUING;

        zombie.setState(ZombieState.PURSUING);

        assignDestination(
                world.getTileMap(),
                entity,
                zombie,
                targetPosition.x(),
                targetPosition.y(),
                changedTarget || changedState,
                time
        );
    }

    private void attack(
            WorldState world,
            Entity attacker,
            Entity victim,
            InfectionSystem infectionSystem,
            long time
    ) {

        HealthComponent health = victim
                .getComponent(HealthComponent.class)
                .orElse(null);

        if (health == null || !health.isAlive()) {
            return;
        }

        PositionComponent attackerPosition = attacker
                .getComponent(PositionComponent.class)
                .orElseThrow();

        PositionComponent victimPosition = victim
                .getComponent(PositionComponent.class)
                .orElseThrow();

        attacker.addComponent(
                new AttackEvidenceComponent(
                        victim.getId(),
                        attackerPosition.x(),
                        attackerPosition.y(),
                        victimPosition.x(),
                        victimPosition.y(),
                        time
                )
        );

        Random random = attacker
                .getComponent(MovementComponent.class)
                .orElseThrow()
                .getRandom();

        ZombieAttackOutcome outcome =
                ZombieAttackResolver.resolve(
                        variant(attacker),
                        random
                );

        if (outcome == ZombieAttackOutcome.MISSED) {

            return;
        }

        if (outcome == ZombieAttackOutcome.BITE
                && !health.isInfected()
                && random.nextDouble()
                    < ZombieConfig.INFECTION_PROBABILITY) {

            infectionSystem.infect(
                    world,
                    victim,
                    time,
                    attacker.getId()
            );
        }

        health.applyWound(
                outcome == ZombieAttackOutcome.BITE
                        ? HealthComponent.WoundType.BITE
                        : HealthComponent.WoundType.TRAUMA,
                time, attacker.getId(), variant(attacker).getAttackDamage()
        );

        if (!health.isAlive()) {

            deathSystem.kill(
                    world,
                    victim,
                    time,
                    "Zombie attack"
            );
        }
    }

    private boolean audibleThroughWalls(PositionComponent listener, SoundEvent event) {
        if (event.type() != SoundType.FOOTSTEPS && event.type() != SoundType.RUNNING) {
            return true;
        }

        long source = visibility.buildingAt(event.x(), event.y());
        long destination = visibility.buildingAt(listener.x(), listener.y());
        if (source == destination) {
            return true;
        }

        double dx = listener.x() - event.x();
        double dy = listener.y() - event.y();
        double reducedRadius = event.type().getRadius() * 0.35;
        return dx * dx + dy * dy < reducedRadius * reducedRadius;
    }

    private void investigateMemory(
            WorldState world,
            Entity entity,
            ZombieComponent zombie,
            ZombieMemoryComponent memory,
            PositionComponent position,
            boolean lostTarget,
            long time
    ) {

        if (zombie.getState() == ZombieState.SEARCHING) {

            searchArea(
                    world,
                    entity,
                    zombie,
                    memory,
                    time
            );

            return;
        }

        double distance = Math.hypot(
                memory.getLastKnownX() - position.x(),
                memory.getLastKnownY() - position.y()
        );

        if (distance <=
                ZombieBehaviorConfig.ARRIVAL_DISTANCE) {

            stopMovement(entity);

            zombie.setState(ZombieState.SEARCHING);

            memory.beginSearch(
                    time,
                    ZombieBehaviorConfig.SEARCH_DURATION
            );

            searchArea(
                    world,
                    entity,
                    zombie,
                    memory,
                    time
            );

            return;
        }

        boolean changedState =
                zombie.getState()
                        != ZombieState.INVESTIGATING;

        zombie.setState(ZombieState.INVESTIGATING);

        assignDestination(
                world.getTileMap(),
                entity,
                zombie,
                memory.getLastKnownX(),
                memory.getLastKnownY(),
                lostTarget || changedState,
                time
        );
    }

    private void searchArea(
            WorldState world,
            Entity entity,
            ZombieComponent zombie,
            ZombieMemoryComponent memory,
            long time
    ) {

        MovementComponent movement = entity
                .getComponent(MovementComponent.class)
                .orElseThrow();

        if (movement.hasDestination()
                || time < memory.getNextSearchTime()) {

            return;
        }

        Random random = movement.getRandom();

        double angle = random.nextDouble()
                * Math.PI * 2;

        double radius = 8
                + random.nextDouble()
                * (ZombieBehaviorConfig.SEARCH_RADIUS - 8);

        double x = memory.getLastKnownX()
                + Math.cos(angle) * radius;

        double y = memory.getLastKnownY()
                + Math.sin(angle) * radius;

        memory.recordSearchAttempt(
                time + ZombieBehaviorConfig.SEARCH_RETRY_INTERVAL
        );

        assignDestination(
                world.getTileMap(),
                entity,
                zombie,
                x,
                y,
                true,
                time
        );
    }

    private boolean leaveBuilding(
            WorldState world,
            Entity entity,
            ZombieComponent zombie,
            PositionComponent position,
            MovementComponent movement,
            long time
    ) {

        long buildingId = visibility.buildingAt(position.x(), position.y());

        if (buildingId < 0) {
            return false;
        }

        if (zombie.getState() == ZombieState.WANDERING
                && movement.hasDestination()
                && visibility.buildingAt(
                        movement.getDestinationX(), movement.getDestinationY()
                ) < 0) {
            return true;
        }

        Entity building = world.getEntity(buildingId).orElse(null);
        if (building == null) {
            return false;
        }

        BuildingComponent footprint = building.getComponent(BuildingComponent.class)
                .orElseThrow();
        PositionComponent origin = building.getComponent(PositionComponent.class)
                .orElseThrow();
        TileMap map = world.getTileMap();
        double clearance = map.getTileSize() / 4.0;

        double[][] exits = {
                {origin.x() - clearance, position.y()},
                {origin.x() + footprint.width() + clearance, position.y()},
                {position.x(), origin.y() - clearance},
                {position.x(), origin.y() + footprint.height() + clearance}
        };

        double[] nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;

        for (double[] exit : exits) {

            double distance = Math.hypot(exit[0] - position.x(), exit[1] - position.y());

            if (distance < nearestDistance
                    && visibility.buildingAt(exit[0], exit[1]) < 0
                    && DirectNavigation.canTravel(
                            map, position.x(), position.y(), exit[0], exit[1]
                    )) {

                nearest = exit;
                nearestDistance = distance;
            }
        }

        if (nearest == null) {
            return false;
        }

        zombie.setState(ZombieState.WANDERING);

        return assignDestination(
                map, entity, zombie, nearest[0], nearest[1], true, time
        );
    }

    private void updateAmbientBehavior(
            WorldState world,
            Entity entity,
            ZombieComponent zombie,
            PositionComponent position,
            long time
    ) {

        MovementComponent movement = entity
                .getComponent(MovementComponent.class)
                .orElseThrow();

        if (zombie.getState() == ZombieState.WANDERING
                && movement.hasDestination()) {

            return;
        }

        if (zombie.getState() != ZombieState.DORMANT) {

            beginDormancy(entity, zombie, time);

            return;
        }

        if (time < zombie.getNextDecisionTime()) {
            return;
        }

        Random random = movement.getRandom();

        if (random.nextDouble()
                >= ZombieBehaviorConfig.WANDER_PROBABILITY) {

            beginDormancy(entity, zombie, time);

            return;
        }

        for (int attempt = 0; attempt < 4; attempt++) {

            double angle = random.nextDouble()
                    * Math.PI * 2;

            double distance =
                    ZombieBehaviorConfig.WANDER_MIN_DISTANCE
                    + random.nextDouble()
                    * (
                        ZombieBehaviorConfig.WANDER_MAX_DISTANCE
                        - ZombieBehaviorConfig.WANDER_MIN_DISTANCE
                    );

            double x = position.x()
                    + Math.cos(angle) * distance;

            double y = position.y()
                    + Math.sin(angle) * distance;

            boolean protectedDestination = world.getEntity(visibility.buildingAt(x, y))
                    .flatMap(building -> building.getComponent(FortificationComponent.class))
                    .map(FortificationComponent::isBarricaded).orElse(false);
            if (protectedDestination) {
                continue;
            }

            zombie.setState(ZombieState.WANDERING);

            if (assignDestination(
                    world.getTileMap(),
                    entity,
                    zombie,
                    x,
                    y,
                    true,
                    time
            )) {

                return;
            }
        }

        beginDormancy(entity, zombie, time);
    }

    private void beginDormancy(
            Entity entity,
            ZombieComponent zombie,
            long time
    ) {

        stopMovement(entity);

        zombie.setTargetId(null);

        zombie.setState(ZombieState.DORMANT);

        Random random = entity
                .getComponent(MovementComponent.class)
                .orElseThrow()
                .getRandom();

        long duration = random.nextLong(
                ZombieBehaviorConfig.MIN_DORMANT_DURATION,
                ZombieBehaviorConfig.MAX_DORMANT_DURATION + 1
        );

        zombie.setNextDecisionTime(
                time + duration
        );
    }

    private boolean assignDestination(
            TileMap map,
            Entity entity,
            ZombieComponent zombie,
            double x,
            double y,
            boolean force,
            long time
    ) {

        PositionComponent position = entity
                .getComponent(PositionComponent.class)
                .orElseThrow();

        MovementComponent movement = entity
                .getComponent(MovementComponent.class)
                .orElseThrow();

        NavigationComponent navigation = entity
                .getComponent(NavigationComponent.class)
                .orElseThrow();

        GridPoint start = toGrid(
                map, position.x(), position.y()
        );

        GridPoint goal = toGrid(map, x, y);

        if (!walkable(map, start)
                || !walkable(map, goal)) {

            stopMovement(entity);

            return false;
        }

        // Direct pursuit updates every second, regardless
        // of the zombie variant.
        if (zombie.getState() == ZombieState.PURSUING
                && DirectNavigation.canTravel(
                        map,
                        position.x(),
                        position.y(),
                        x,
                        y
                )) {

            navigation.clear();

            movement.setDestination(x, y);

            return true;
        }

        if (!force && movement.hasDestination()) {

            GridPoint previousGoal = toGrid(
                    map,
                    movement.getDestinationX(),
                    movement.getDestinationY()
            );

            if (previousGoal.equals(goal)) {

                movement.setDestination(x, y);

                return true;
            }

            if (time < zombie.getNextDecisionTime()) {

                return true;
            }
        }

        if (!force && !movement.hasDestination()
                && time < zombie.getNextDecisionTime()) {

            return false;
        }

        long interval =
                variant(entity) == ZombieVariant.ALPHA
                        ? ZombieBehaviorConfig.ALPHA_REPLAN_INTERVAL
                        : ZombieBehaviorConfig.WALKER_REPLAN_INTERVAL;

        zombie.setNextDecisionTime(
                time + interval
        );

        List<GridPoint> path = start.equals(goal)
                ? List.of()
                : pathfinder.findPath(map, start, goal);

        if (!start.equals(goal) && path.isEmpty()) {

            stopMovement(entity);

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
                && map.getTerrain(point.x(), point.y())
                        .isWalkable();
    }

    private ZombieVariant variant(Entity entity) {

        return entity
                .getComponent(ZombieVariantComponent.class)
                .map(ZombieVariantComponent::variant)
                .orElse(ZombieVariant.WALKER);
    }

    private boolean isLiving(Entity entity) {

        return entity
                .getComponent(HealthComponent.class)
                .map(HealthComponent::isAlive)
                .orElse(false);
    }

    private void stopMovement(Entity entity) {

        entity.getComponent(MovementComponent.class)
                .ifPresent(
                        MovementComponent::clearDestination
                );

        entity.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);
    }
}
