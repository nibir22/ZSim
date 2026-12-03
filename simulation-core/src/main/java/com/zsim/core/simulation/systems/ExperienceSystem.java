package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.*;
import com.zsim.core.skills.SkillType;
import com.zsim.core.world.WorldState;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class ExperienceSystem {

    private final Map<Long, Progress> progress =
            new HashMap<>();

    private static final class Progress {

        double x;
        double y;

        double walkingDistance;

        double nerve;

        int kills;
        int collections;
        int deliveries;

        long time;
    }

    public void update(
            WorldState world,
            long time,
            EventChronicle chronicle
    ) {

        for (Entity human : world.getEntities()) {

            if (!human.hasComponent(HumanComponent.class)
                    || !human.getComponent(HealthComponent.class)
                            .map(HealthComponent::isAlive)
                            .orElse(false)) {

                continue;
            }

            observe(world, human, time, chronicle);
        }
    }

    private void observe(
            WorldState world,
            Entity human,
            long time,
            EventChronicle chronicle
    ) {

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        SkillComponent skills = human
                .getComponent(SkillComponent.class)
                .orElse(null);

        if (position == null || skills == null) {

            return;
        }

        int kills = human
                .getComponent(CombatComponent.class)
                .map(CombatComponent::getKills)
                .orElse(0);

        int collections = human
                .getComponent(SupplyDeliveryComponent.class)
                .map(SupplyDeliveryComponent::getCompletedTrips)
                .orElse(0);

        int deliveries = human
                .getComponent(SupplyDeliveryComponent.class)
                .map(SupplyDeliveryComponent::getCompletedDeliveries)
                .orElse(0);

        double nerve = human
                .getComponent(PsychologyComponent.class)
                .map(PsychologyComponent::getNerve)
                .orElse(1.0);

        Progress state = progress.get(human.getId());

        if (state == null) {

            state = new Progress();

            state.x = position.x();
            state.y = position.y();

            state.kills = kills;
            state.collections = collections;
            state.deliveries = deliveries;
            state.nerve = nerve;
            state.time = time;

            progress.put(human.getId(), state);

            return;
        }

        double distance = Math.hypot(
                position.x() - state.x,
                position.y() - state.y
        );

        long elapsed = Math.max(1, time - state.time);

        // Ignore abnormal position jumps.

        if (distance <= elapsed * 6.0) {

            state.walkingDistance += distance;
        }

        // Every kilometre of physical movement provides
        // a small amount of fitness experience.

        while (state.walkingDistance >= 1000) {

            improve(
                    world, human, skills, SkillType.FITNESS,
                    0.35, time, chronicle
            );

            state.walkingDistance -= 1000;
        }

        if (kills > state.kills) {

            improve(
                    world, human, skills, SkillType.COMBAT,
                    (kills - state.kills) * 1.5,
                    time, chronicle
            );
        }

        if (collections > state.collections) {

            improve(
                    world, human, skills, SkillType.SCAVENGING,
                    (collections - state.collections) * 0.8,
                    time, chronicle
            );
        }

        if (deliveries > state.deliveries) {

            improve(
                    world, human, skills, SkillType.NAVIGATION,
                    (deliveries - state.deliveries) * 0.5,
                    time, chronicle
            );
        }

        if (nerve > state.nerve) {

            chronicle.publish(
                    world, time,
                    EventCategory.PROGRESSION,
                    EventImportance.NORMAL,
                    String.format(
                            Locale.ROOT,
                            "Nerve improved from %.2f to %.2f.",
                            state.nerve, nerve
                    ),
                    human.getId()
            );
        }

        state.x = position.x();
        state.y = position.y();

        state.kills = kills;
        state.collections = collections;
        state.deliveries = deliveries;
        state.nerve = nerve;
        state.time = time;
    }

    private void improve(
            WorldState world,
            Entity human,
            SkillComponent skills,
            SkillType skill,
            double experience,
            long time,
            EventChronicle chronicle
    ) {

        double before = skills.getLevel(skill);

        // Higher skill levels become harder to improve.

        double difficulty =
                Math.max(0.1, 1 - before / 110.0);

        double after = Math.min(
                100, before + experience * difficulty
        );

        skills.setLevel(skill, after);

        int oldLevel = (int) Math.floor(displayLevel(before));
        int newLevel = (int) Math.floor(displayLevel(after));

        if (newLevel > oldLevel) {

            chronicle.publish(
                    world, time,
                    EventCategory.PROGRESSION,
                    EventImportance.NORMAL,
                    skill.name() + " improved to level "
                            + newLevel + ".",
                    human.getId()
            );
        }
    }

    private double displayLevel(double internalLevel) {

        return 1 + internalLevel * 0.09;
    }
}
