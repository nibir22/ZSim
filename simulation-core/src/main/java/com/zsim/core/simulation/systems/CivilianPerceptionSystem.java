package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.spatial.SpatialIndex;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.zombie.ZombieConfig;
import com.zsim.core.zombie.ZombieState;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CivilianPerceptionSystem {

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    private final SpatialIndex zombiesNearby =
            new SpatialIndex(40);

    public void update(
            WorldState world,
            List<Entity> humans,
            long time
    ) {

        visibility.initialize(world);

        zombiesNearby.clear();

        Set<Long> attackedVictims = new HashSet<>();

        for (Entity entity : humans) {

            entity.getComponent(AttackEvidenceComponent.class)
                    .filter(event ->
                            event.simulationTime() == time)
                    .ifPresent(event ->
                            attackedVictims.add(event.victimId()));

            if (isActiveZombie(entity)) {

                zombiesNearby.insert(entity);
            }
        }

        for (Entity human : humans) {

            if (!isLiving(human)
                    || human.hasComponent(
                            OutbreakAwarenessComponent.class
                    )) {

                continue;
            }

            if (attackedVictims.contains(human.getId())) {

                confirmThreat(
                        human, time,
                        "Personally attacked"
                );

                continue;
            }

            observeSurroundings(world, human, time);
        }
    }

    public void observeAttacks(
            WorldState world,
            List<Entity> humans,
            long time
    ) {

        visibility.initialize(world);

        for (Entity attacker : humans) {

            AttackEvidenceComponent event = attacker
                    .getComponent(AttackEvidenceComponent.class)
                    .orElse(null);

            if (event == null
                    || event.simulationTime() != time) {

                continue;
            }

            for (Entity observer : humans) {

                if (!isLiving(observer)
                        || observer.hasComponent(
                                OutbreakAwarenessComponent.class
                        )) {

                    continue;
                }

                if (observer.getId() == event.victimId()) {

                    confirmThreat(
                            observer,
                            time,
                            "Personally attacked"
                    );

                    continue;
                }

                PositionComponent position = observer
                        .getComponent(PositionComponent.class)
                        .orElse(null);

                if (position == null) {
                    continue;
                }

                double distance = Math.hypot(
                        position.x() - event.attackerX(),
                        position.y() - event.attackerY()
                );

                if (distance
                        <= ZombieConfig.HUMAN_DETECTION_RADIUS
                        && visibility.canSee(
                                position.x(),
                                position.y(),
                                event.attackerX(),
                                event.attackerY()
                        )
                        && visibility.canSee(
                                position.x(),
                                position.y(),
                                event.victimX(),
                                event.victimY()
                        )) {

                    confirmThreat(
                            observer,
                            time,
                            "Witnessed a zombie attack"
                    );
                }
            }
        }
    }

    private void observeSurroundings(
            WorldState world,
            Entity human,
            long time
    ) {

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        if (position == null) {
            return;
        }

        List<Entity> nearby = zombiesNearby.findWithin(
                position.x(),
                position.y(),
                ZombieConfig.HUMAN_DETECTION_RADIUS
        );

        // Directly witnessing an attack provides
        // much stronger evidence than seeing a stranger.
        for (Entity zombie : nearby) {

            AttackEvidenceComponent event = zombie
                    .getComponent(AttackEvidenceComponent.class)
                    .orElse(null);

            if (event != null
                    && event.simulationTime() == time
                    && visibility.canSee(
                            position.x(),
                            position.y(),
                            event.attackerX(),
                            event.attackerY()
                    )
                    && visibility.canSee(
                            position.x(),
                            position.y(),
                            event.victimX(),
                            event.victimY()
                    )) {

                confirmThreat(
                        human, time,
                        "Witnessed a zombie attack"
                );

                return;
            }
        }

        Entity observed = zombiesNearby.findNearest(
                position.x(),
                position.y(),
                ZombieConfig.HUMAN_DETECTION_RADIUS,
                candidate -> visibility.canSee(
                        human, candidate
                )
        );

        CivilianSuspicionComponent suspicion = human
                .getComponent(CivilianSuspicionComponent.class)
                .orElse(null);

        if (observed == null) {

            if (suspicion != null) {
                suspicion.decay(5);
            }

            return;
        }

        if (suspicion == null) {

            suspicion = new CivilianSuspicionComponent();

            human.addComponent(suspicion);
        }

        ZombieComponent zombie = observed
                .getComponent(ZombieComponent.class)
                .orElseThrow();

        boolean hostile =
                isObservablyHostile(world, human, zombie);

        double cautiousness = personality(
                human, PersonalityAttribute.CAUTIOUSNESS
        );

        double curiosity = personality(
                human, PersonalityAttribute.CURIOSITY
        );

        double courage = personality(
                human, PersonalityAttribute.COURAGE
        );

        double increase;

        if (hostile) {

            increase = 12 + cautiousness * 8;

        } else {

            // Passive behavior alone cannot confirm
            // that a person is a zombie.
            increase = Math.min(
                    3,
                    Math.max(
                            0,
                            40 - suspicion.getSuspicion()
                    )
            );
        }

        suspicion.observe(
                observed.getId(),
                time,
                increase
        );

        if (suspicion.getSuspicion() >= 100) {

            confirmThreat(
                    human, time,
                    "Observed sustained hostile behavior"
            );

            return;
        }

        boolean cautiousWithdrawal =
                suspicion.getSuspicion() >= 20
                && cautiousness > 0.65
                && courage < 0.6;

        boolean curiousObservation =
                suspicion.getSuspicion() >= 15
                && curiosity > 0.6;

        if (cautiousWithdrawal) {

            boolean alreadyObserving =
                    suspicion.isObserving();

            suspicion.setObserving(true);

            moveCautiouslyAway(
                    world,
                    human,
                    observed,
                    alreadyObserving
            );

        } else if (curiousObservation) {

            suspicion.setObserving(true);

            stop(human);

            setActivity(
                    human, ActivityType.IDLE
            );

        } else {

            // Less concerned civilians continue
            // their ordinary activities.
            suspicion.setObserving(false);
        }
    }

    private boolean isObservablyHostile(
            WorldState world,
            Entity observer,
            ZombieComponent zombie
    ) {

        if (zombie.getState() != ZombieState.PURSUING
                && zombie.getState() != ZombieState.ATTACKING) {

            return false;
        }

        Long targetId = zombie.getTargetId();

        if (targetId == null) {
            return false;
        }

        if (targetId == observer.getId()) {
            return true;
        }

        Entity target = world
                .getEntity(targetId)
                .orElse(null);

        return target != null
                && isLiving(target)
                && visibility.canSee(observer, target);
    }

    private void moveCautiouslyAway(
            WorldState world,
            Entity human,
            Entity observed,
            boolean alreadyObserving
    ) {

        HumanComponent identity = human
                .getComponent(HumanComponent.class)
                .orElse(null);

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElse(null);

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        PositionComponent danger = observed
                .getComponent(PositionComponent.class)
                .orElse(null);

        if (identity == null
                || identity.age() < 3
                || movement == null
                || position == null
                || danger == null) {

            return;
        }

        if (alreadyObserving && movement.hasDestination()) {
            return;
        }

        double dx = position.x() - danger.x();
        double dy = position.y() - danger.y();

        double distance = Math.hypot(dx, dy);

        if (distance < 0.001) {

            stop(human);

            return;
        }

        TileMap map = world.getTileMap();

        double x = position.x() + dx / distance * 15;
        double y = position.y() + dy / distance * 15;

        int tx = (int) Math.floor(x / map.getTileSize());
        int ty = (int) Math.floor(y / map.getTileSize());

        stop(human);

        if (!map.isInside(tx, ty)
                || !map.getTerrain(tx, ty).isWalkable()) {

            setActivity(human, ActivityType.IDLE);

            return;
        }

        movement.setDestination(x, y);

        setActivity(
                human, ActivityType.TRAVELLING
        );
    }

    private void confirmThreat(
            Entity human,
            long time,
            String reason
    ) {

        human.addComponent(
                new OutbreakAwarenessComponent(
                        time, reason
                )
        );

        human.getComponent(CivilianSuspicionComponent.class)
                .ifPresent(CivilianSuspicionComponent::clear);

        human.getComponent(LeisureComponent.class)
                .ifPresent(LeisureComponent::reset);

        human.getComponent(IndoorMovementComponent.class)
                .ifPresent(IndoorMovementComponent::reset);

        stop(human);

        setActivity(human, ActivityType.IDLE);
    }

    private double personality(
            Entity human,
            PersonalityAttribute attribute
    ) {

        return human
                .getComponent(PersonalityComponent.class)
                .map(p -> p.get(attribute))
                .orElse(0.5);
    }

    private boolean isActiveZombie(Entity entity) {

        return entity
                .getComponent(ZombieComponent.class)
                .map(ZombieComponent::isActive)
                .orElse(false);
    }

    private boolean isLiving(Entity entity) {

        return entity
                .getComponent(HealthComponent.class)
                .map(HealthComponent::isAlive)
                .orElse(false);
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
