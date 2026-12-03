package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.infection.InfectionConfig;
import com.zsim.core.infection.InfectionStage;
import com.zsim.core.residence.ResidenceSystem;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.world.WorldState;

import java.util.List;
import java.util.Random;

public final class InfectionSystem {

    public boolean infect(
            WorldState world,
            Entity human,
            long time,
            Long sourceId
    ) {

        HealthComponent health = human
                .getComponent(HealthComponent.class)
                .orElse(null);

        if (health == null
                || !health.isAlive()
                || health.isInfected()
                || human.hasComponent(InfectionComponent.class)) {

            return false;
        }

        SeedManager seeds =
                new SeedManager(world.getSeed());

        Random random = seeds.createRandom(
                "infection/" + human.getId() + "/" + time
        );

        long incubation = random.nextLong(
                InfectionConfig.MIN_INCUBATION,
                InfectionConfig.MAX_INCUBATION + 1
        );

        long symptomaticDuration = random.nextLong(
                InfectionConfig.MIN_SYMPTOMATIC_DURATION,
                InfectionConfig.MAX_SYMPTOMATIC_DURATION + 1
        );

        long symptomTime = time + incubation;

        long terminalTime =
                symptomTime + symptomaticDuration;

        human.addComponent(
                new InfectionComponent(
                        time,
                        symptomTime,
                        terminalTime,
                        sourceId
                )
        );

        health.setInfected(true);

        return true;
    }

    public void update(
            WorldState world,
            List<Entity> humans,
            long time
    ) {

        for (Entity human : humans) {

            InfectionComponent infection = human
                    .getComponent(InfectionComponent.class)
                    .orElse(null);

            HealthComponent health = human
                    .getComponent(HealthComponent.class)
                    .orElse(null);

            if (infection == null
                    || health == null
                    || !health.isAlive()) {

                continue;
            }

            InfectionStage stage =
                    infection.getStage(time);

            switch (stage) {

                case INCUBATING -> {
                    // No direct health damage yet.
                }

                case SYMPTOMATIC -> {

                    health.damage(
                            InfectionConfig.DAMAGE_PER_MINUTE
                    );
                }

                case TERMINAL -> {

                    health.damage(health.getHealth());
                }
            }

            if (!health.isAlive()) {

                handleDeath(world, human, time);
            }
        }
    }

    private void handleDeath(
            WorldState world,
            Entity human,
            long time
    ) {

        if (human.hasComponent(DeathComponent.class)) {
            return;
        }

        human.addComponent(
                new DeathComponent(
                        time,
                        "Zombie infection"
                )
        );

        human.getComponent(MovementComponent.class)
                .ifPresent(
                        MovementComponent::clearDestination
                );

        human.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);

        human.getComponent(IndoorMovementComponent.class)
                .ifPresent(IndoorMovementComponent::reset);

        human.getComponent(ActivityComponent.class)
                .ifPresent(activity -> {

                    activity.setIntendedActivity(
                            ActivityType.IDLE
                    );

                    activity.setCurrentActivity(
                            ActivityType.IDLE
                    );
                });

        ResidenceSystem residenceSystem =
                new ResidenceSystem(world);

        residenceSystem.releaseTemporaryShelter(
                human.getId()
        );

        residenceSystem.abandonResidence(
                human.getId(),
                time,
                "Death from infection"
        );

        human.getComponent(OccupationComponent.class)
                .ifPresent(occupation -> {

                    occupation.getWorkplaceId()
                            .ifPresent(workplaceId -> {

                                world.getEntity(workplaceId)
                                        .flatMap(building ->
                                                building.getComponent(
                                                        WorkplaceComponent.class
                                                ))
                                        .ifPresent(workplace ->
                                                workplace.removeEmployee(
                                                        human.getId()
                                                ));
                            });
                });

        System.out.println(
                "Agent #" + human.getId()
                + " died from zombie infection."
        );
    }
}
