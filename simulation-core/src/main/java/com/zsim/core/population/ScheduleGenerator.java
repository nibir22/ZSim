package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.occupation.OccupationType;
import com.zsim.core.world.WorldState;

import java.util.Random;

public final class ScheduleGenerator {

    public void generate(WorldState world) {

        SeedManager seeds =
                new SeedManager(world.getSeed());

        for (Entity human : world.getEntities()) {

            if (!human.hasComponent(HumanComponent.class)
                    || human.hasComponent(ScheduleComponent.class)) {
                continue;
            }

            Random random = seeds.createRandom(
                    "schedule/" + human.getId()
            );

            human.addComponent(
                    createSchedule(human, random)
            );

            human.addComponent(
                    new ActivityComponent()
            );
        }
    }

    private ScheduleComponent createSchedule(
            Entity human,
            Random random
    ) {

        int age = human
                .getComponent(HumanComponent.class)
                .orElseThrow()
                .age();

        OccupationComponent occupation = human
                .getComponent(OccupationComponent.class)
                .orElseThrow();

        boolean nightOwl = human
                .getComponent(TraitComponent.class)
                .map(traits -> traits.hasTrait("night_owl"))
                .orElse(false);

        int variation = random.nextInt(61) - 30;

        int sleepStart = wrap(22 * 60 + variation);
        int sleepEnd = wrap(6 * 60 + 30 + variation);

        int workStart = -1;
        int workEnd = -1;

        if (occupation.hasWorkplace()) {

            workStart = 8 * 60 + variation;

            if (occupation.getOccupation()
                    == OccupationType.FARMER) {

                workStart = 6 * 60 + variation;
            }

            workEnd = wrap(workStart + 8 * 60);

            sleepEnd = wrap(workStart - 90);
            sleepStart = wrap(sleepEnd - 8 * 60);

            if (isShiftOccupation(occupation.getOccupation())
                    && random.nextDouble() < 0.20) {

                workStart = wrap(22 * 60 + variation);
                workEnd = wrap(workStart + 8 * 60);

                sleepStart = wrap(workEnd + 120);
                sleepEnd = wrap(sleepStart + 8 * 60);

            } else if (nightOwl) {

                sleepStart = wrap(sleepStart + 60);
            }

        } else if (age < 6) {

            sleepStart = wrap(19 * 60 + variation);
            sleepEnd = wrap(7 * 60 + variation);

        } else if (age < 18) {

            sleepStart = wrap(21 * 60 + variation);
            sleepEnd = wrap(7 * 60 + variation);

        } else if (nightOwl) {

            sleepStart = wrap(sleepStart + 120);
            sleepEnd = wrap(sleepEnd + 120);
        }

        return new ScheduleComponent(
                sleepStart,
                sleepEnd,
                workStart,
                workEnd
        );
    }

    private boolean isShiftOccupation(
            OccupationType occupation
    ) {

        return switch (occupation) {

            case DOCTOR, NURSE,
                 POLICE_OFFICER, FIREFIGHTER -> true;

            default -> false;
        };
    }

    private int wrap(int minute) {
        return Math.floorMod(minute, 1440);
    }
}
