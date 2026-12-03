package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.residence.ResidenceSystem;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.world.WorldState;

public final class DeathSystem {

    public void kill(
            WorldState world,
            Entity human,
            long time,
            String cause
    ) {

        HealthComponent health = human
                .getComponent(HealthComponent.class)
                .orElseThrow();

        health.damage(health.getHealth());

        if (human.hasComponent(DeathComponent.class)) {
            return;
        }

        human.addComponent(
                new DeathComponent(time, cause)
        );

        human.getComponent(MovementComponent.class)
                .ifPresent(MovementComponent::clearDestination);

        human.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);

        human.getComponent(IndoorMovementComponent.class)
                .ifPresent(IndoorMovementComponent::reset);

        human.getComponent(LeisureComponent.class)
                .ifPresent(LeisureComponent::reset);

        human.getComponent(ThreatComponent.class)
                .ifPresent(ThreatComponent::clear);

        human.getComponent(ActivityComponent.class)
                .ifPresent(activity -> {

                    activity.setCurrentActivity(ActivityType.IDLE);
                    activity.setIntendedActivity(ActivityType.IDLE);
                });

        ResidenceSystem residences =
                new ResidenceSystem(world);

        residences.releaseTemporaryShelter(human.getId());

        residences.abandonResidence(
                human.getId(),
                time,
                cause
        );

        human.getComponent(OccupationComponent.class)
                .ifPresent(occupation ->
                        occupation.getWorkplaceId()
                                .ifPresent(workplaceId ->
                                        world.getEntity(workplaceId)
                                                .flatMap(building ->
                                                        building.getComponent(
                                                                WorkplaceComponent.class
                                                        ))
                                                .ifPresent(workplace ->
                                                        workplace.removeEmployee(
                                                                human.getId()
                                                        ))));
    }
}
