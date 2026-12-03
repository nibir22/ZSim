package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.world.WorldState;
import com.zsim.core.zombie.*;

import java.util.List;
import java.util.Random;

public final class ReanimationSystem {

    public void update(
            WorldState world,
            List<Entity> humans,
            long time
    ) {

        for (Entity human : humans) {

            if (human.hasComponent(ZombieComponent.class)) {
                continue;
            }

            HealthComponent health = human
                    .getComponent(HealthComponent.class)
                    .orElse(null);

            DeathComponent death = human
                    .getComponent(DeathComponent.class)
                    .orElse(null);

            if (health == null
                    || health.isAlive()
                    || !health.isInfected()
                    || death == null
                    || !human.hasComponent(
                            PositionComponent.class
                    )) {

                continue;
            }

            if (time >= getReanimationTime(
                    world, human, death
            )) {

                reanimate(world, human, time);
            }
        }
    }

    private long getReanimationTime(
            WorldState world,
            Entity human,
            DeathComponent death
    ) {

        Random random = new SeedManager(world.getSeed())
                .createRandom(
                        "reanimation/delay/" + human.getId()
                );

        long delay = random.nextLong(
                ZombieConfig.MIN_REANIMATION_DELAY,
                ZombieConfig.MAX_REANIMATION_DELAY + 1
        );

        return death.simulationTime() + delay;
    }

    private void reanimate(
            WorldState world,
            Entity human,
            long time
    ) {

        SeedManager seeds =
                new SeedManager(world.getSeed());

        Random random = seeds.createRandom(
                "zombie/" + human.getId()
        );

        boolean patientZero = human
                .getComponent(InfectionComponent.class)
                .map(infection ->
                        infection.getSourceId().isEmpty())
                .orElse(false);

        ZombieVariant variant =
                ZombieVariantSelector.select(
                        patientZero, random
                );

        double speed =
                ZombieVariantSelector.generateSpeed(
                        variant, random
                );

        ZombieComponent zombie =
                new ZombieComponent(time);

        zombie.setNextDecisionTime(
                time + ZombieConfig.MIN_IDLE_DURATION
        );

        human.removeComponent(StaminaComponent.class);

        human.addComponent(zombie);

        human.addComponent(
                new ZombieVariantComponent(variant)
        );

        human.addComponent(
                new ZombieHealthComponent(variant.getHealth())
        );

        human.addComponent(
                new MovementComponent(
                        speed,
                        seeds.deriveSeed(
                                "zombie/movement/" + human.getId()
                        )
                )
        );

        human.addComponent(
                new NavigationComponent()
        );

        System.out.println(
                "Reanimated zombie: Agent #"
                + human.getId()
                + " | Variant: " + variant
                + " | Patient Zero: " + patientZero
        );
    }
}
