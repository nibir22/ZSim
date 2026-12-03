package com.zsim.core.events;

import com.zsim.core.components.*;
import com.zsim.core.world.WorldState;

import java.util.ArrayList;
import java.util.List;

public final class PopulationChronicle {

    public record DailyRecord(
            long day,
            long time,
            int healthy,
            int infected,
            int zombies,
            int destroyedZombies,
            int otherDeceased,
            int outbreakAware,
            int evacuated
    ) {

        public int living() {

            return healthy + infected;
        }

        public int totalPopulation() {

            return healthy
                    + infected
                    + zombies
                    + destroyedZombies
                    + otherDeceased + evacuated;
        }
    }

    private final List<DailyRecord> records =
            new ArrayList<>();

    private long lastDay = -1;

    public void update(
            WorldState world,
            long time
    ) {

        long day = time / 86400 + 1;

        if (day == lastDay) {
            return;
        }

        lastDay = day;

        int healthy = 0;
        int infected = 0;
        int zombies = 0;
        int destroyed = 0;
        int deceased = 0;
        int aware = 0;

        for (var entity : world.getEntities()) {

            if (!entity.hasComponent(
                    HumanComponent.class)) {

                continue;
            }

            ZombieComponent zombie = entity
                    .getComponent(ZombieComponent.class)
                    .orElse(null);

            if (zombie != null) {

                if (zombie.isActive()) {

                    zombies++;

                } else {

                    destroyed++;
                }

                continue;
            }

            HealthComponent health = entity
                    .getComponent(HealthComponent.class)
                    .orElse(null);

            if (health == null) {
                continue;
            }

            if (!health.isAlive()) {

                deceased++;

                continue;
            }

            if (health.isInfected()) {

                infected++;

            } else {

                healthy++;
            }

            if (entity.hasComponent(
                    OutbreakAwarenessComponent.class)) {

                aware++;
            }
        }

        DailyRecord record = new DailyRecord(
                day, time,
                healthy, infected,
                zombies, destroyed,
                deceased, aware, world.getEvacuatedCount()
        );

        records.add(record);

        System.out.println(
                "\n========== DAY " + day
                + " POPULATION =========="
        );

        System.out.println(
                "Living humans: " + record.living()
                + " | Healthy: " + healthy
                + " | Infected: " + infected
        );

        System.out.println(
                "Active zombies: " + zombies
                + " | Destroyed zombies: " + destroyed
        );

        System.out.println(
                "Other deceased: " + deceased
                + " | Outbreak-aware: " + aware + " | Evacuated: " + record.evacuated()
        );

        System.out.println(
                "Total population: "
                + record.totalPopulation()
        );

        System.out.println(
                "====================================\n"
        );
    }

    public List<DailyRecord> getRecords() {

        return List.copyOf(records);
    }
}
