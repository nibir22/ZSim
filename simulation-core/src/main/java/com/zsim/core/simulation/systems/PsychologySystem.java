package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.world.WorldState;

public final class PsychologySystem {

    public void update(WorldState world, long time) {

        for (Entity human : world.getEntities()) {

            if (!human.hasComponent(HumanComponent.class)
                    || !human.getComponent(HealthComponent.class)
                            .map(HealthComponent::isAlive)
                            .orElse(false)) {

                continue;
            }

            PsychologyComponent psychology = human
                    .getComponent(PsychologyComponent.class)
                    .orElseGet(() -> initialize(human));

            observe(human, psychology, time);
        }
    }

    private PsychologyComponent initialize(Entity human) {

        double courage = personality(
                human, PersonalityAttribute.COURAGE
        );

        double resilience = personality(
                human, PersonalityAttribute.RESILIENCE
        );

        double discipline = personality(
                human, PersonalityAttribute.DISCIPLINE
        );

        int age = human.getComponent(HumanComponent.class)
                .map(HumanComponent::age)
                .orElse(30);

        double nerve = 1
                + courage * 3
                + resilience * 2
                + discipline * 1.5;

        if (age < 12) {

            nerve -= 1.5;

        } else if (age < 18) {

            nerve -= 0.5;
        }

        String occupation = human
                .getComponent(OccupationComponent.class)
                .map(value ->
                        value.getOriginalOccupation().name())
                .orElse("");

        nerve += switch (occupation) {

            case "POLICE_OFFICER", "FIREFIGHTER" -> 1.2;

            case "DOCTOR", "NURSE" -> 0.6;

            default -> 0;
        };

        // Deterministic individual variation.

        java.util.Random random =
                new java.util.Random(human.getId() * 71237L);

        nerve += random.nextDouble() * 1.5 - 0.75;

        PsychologyComponent psychology =
                new PsychologyComponent(nerve);

        human.addComponent(psychology);

        return psychology;
    }

    private void observe(
            Entity human,
            PsychologyComponent psychology,
            long time
    ) {

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        boolean fleeing = threat != null
                && threat.isActivelyFleeing();

        boolean fighting = human
                .getComponent(CombatComponent.class)
                .map(CombatComponent::isFighting)
                .orElse(false);

        double resilience = personality(
                human, PersonalityAttribute.RESILIENCE
        );

        double fatigue = human
                .getComponent(NeedsComponent.class)
                .map(NeedsComponent::getFatigue)
                .orElse(0.0);

        HealthComponent health = human.getComponent(HealthComponent.class).orElse(null);
        double painPressure = health == null ? 0
                : (100 - health.getHealth()) * (health.hasPainRelief(time) ? 0.0125 : 0.025);

        boolean danger = fleeing || fighting;

        if (danger) {

            boolean newEncounter =
                    !psychology.hasActiveEncounter();

            psychology.observeDanger(time);

            double pressure =
                    (10 - psychology.getNerve()) * 0.65
                    + fatigue * 0.025
                    + painPressure
                    + psychology.getStress() * 0.025;

            double panicGain = Math.max(
                    0.25,
                    pressure * (1.2 - resilience * 0.5)
            );

            if (newEncounter) {

                psychology.changePanic(
                        (10 - psychology.getNerve()) * 6
                );
            }

            psychology.changePanic(panicGain);

            psychology.changeStress(
                    0.5 + panicGain * 0.15
            );

            // Low-nerve civilians can briefly freeze
            // when beginning a stressful encounter.

            if (newEncounter
                    && fleeing
                    && !fighting
                    && psychology.getNerve() <= 3.5
                    && psychology.getPanic() >= 35) {

                long duration = Math.round(
                        2 + (4 - psychology.getNerve()) * 3
                );

                psychology.freeze(time, duration);
            }

            return;
        }

        ActivityComponent activity = human
                .getComponent(ActivityComponent.class)
                .orElse(null);

        boolean sleeping = activity != null
                && activity.getCurrentActivity()
                == com.zsim.core.schedule.ActivityType.SLEEPING;

        psychology.changePanic(
                -(1.5 + resilience * 2)
        );

        psychology.changeStress(
                sleeping ? -0.5 : -0.12
        );

        if (psychology.hasActiveEncounter()
                && time - psychology.getLastDangerAt() >= 60) {

            if (psychology.completeEncounter(time)) {

                double experience =
                        10 + resilience * 5;

                psychology.gainNerveExperience(experience);
            }
        }
    }

    private double personality(
            Entity human,
            PersonalityAttribute attribute
    ) {

        return human
                .getComponent(PersonalityComponent.class)
                .map(value -> value.get(attribute))
                .orElse(0.5);
    }
}
