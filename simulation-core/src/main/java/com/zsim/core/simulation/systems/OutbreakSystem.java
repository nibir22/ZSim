package com.zsim.core.simulation.systems;

import com.zsim.core.components.HealthComponent;
import com.zsim.core.components.HumanComponent;
import com.zsim.core.components.ScheduleComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.infection.InfectionConfig;
import com.zsim.core.world.WorldState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public final class OutbreakSystem {

    private final long outbreakTime;

    private boolean started;

    public OutbreakSystem(long simulationStartTime) {

        outbreakTime = simulationStartTime
                + InfectionConfig.OUTBREAK_DELAY;
    }

    public boolean hasStarted() {
        return started;
    }

    public long getOutbreakTime() {
        return outbreakTime;
    }

    public void update(
            WorldState world,
            List<Entity> humans,
            InfectionSystem infectionSystem,
            long time
    ) {

        if (started || time < outbreakTime) {
            return;
        }

        List<Entity> candidates = new ArrayList<>();

        for (Entity human : humans) {

            boolean eligible = human
                    .getComponent(HealthComponent.class)
                    .map(health ->
                            health.isAlive()
                            && !health.isInfected())
                    .orElse(false);

            if (eligible
                    && human.hasComponent(HumanComponent.class)
                    && human.hasComponent(ScheduleComponent.class)) {

                candidates.add(human);
            }
        }

        candidates.sort(
                Comparator.comparingLong(Entity::getId)
        );

        SeedManager seeds =
                new SeedManager(world.getSeed());

        Collections.shuffle(
                candidates,
                seeds.createRandom("outbreak/patient-zero")
        );

        int infected = 0;

        for (Entity human : candidates) {

            if (infected >= InfectionConfig.INITIAL_INFECTED) {
                break;
            }

            boolean success = infectionSystem.infect(
                    world,
                    human,
                    time,
                    null
            );

            if (success) {

                infected++;

                String name = human
                        .getComponent(HumanComponent.class)
                        .orElseThrow()
                        .getFullName();

                System.out.println(
                        "Initial infection: "
                        + name
                        + " | Agent #" + human.getId()
                );
            }
        }

        started = true;

        System.out.println(
                "Outbreak initialized. Infected: "
                + infected
        );
    }
}
