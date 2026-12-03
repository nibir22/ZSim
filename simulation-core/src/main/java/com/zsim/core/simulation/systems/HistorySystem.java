package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.*;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.world.WorldState;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class HistorySystem {

    private final EventChronicle chronicle =
            new EventChronicle();

    private final Map<Long, Snapshot> snapshots =
            new HashMap<>();

    private static final class Snapshot {

        boolean initialized;

        boolean aware;
        boolean infected;
        boolean dead;
        boolean reanimated;
        boolean destroyed;

        boolean fleeing;

        double health = 100;

        int kills;
        int warningsReceived;
        int warningsSent;

        Long residenceId;

        final Map<ResourceType, Integer> collected =
                new EnumMap<>(ResourceType.class);

        final Map<ResourceType, Integer> delivered =
                new EnumMap<>(ResourceType.class);
    }

    public EventChronicle getChronicle() {

        return chronicle;
    }

    public void update(
            WorldState world,
            long time
    ) {

        for (Entity entity : world.getEntities()) {

            if (!entity.hasComponent(
                    HumanComponent.class)) {

                continue;
            }

            observe(world, entity, time);
        }
    }

    private void observe(
            WorldState world,
            Entity human,
            long time
    ) {

        Snapshot previous = snapshots.computeIfAbsent(
                human.getId(),
                id -> new Snapshot()
        );

        String name = human
                .getComponent(HumanComponent.class)
                .orElseThrow()
                .getFullName();

        if (!previous.initialized) {

            previous.initialized = true;

            publish(
                    world, human, time,
                    EventCategory.LIFE,
                    EventImportance.MINOR,
                    name + " was registered in Harlow County."
            );

            human.getComponent(OccupationComponent.class)
                    .ifPresent(occupation -> {

                        publish(
                                world, human, time,
                                EventCategory.LIFE,
                                EventImportance.MINOR,
                                "Initial occupation: "
                                + display(
                                        occupation
                                            .getOriginalOccupation()
                                            .name()
                                )
                        );
                    });
        }

        observeAwareness(
                world, human, previous, time
        );

        observeHealth(
                world, human, previous, time
        );

        observeCombat(
                world, human, previous, time
        );

        observeCommunication(
                world, human, previous, time
        );

        observeSupplies(
                world, human, previous, time
        );

        observeResidence(
                world, human, previous, time
        );
    }

    private void observeAwareness(
            WorldState world,
            Entity human,
            Snapshot previous,
            long time
    ) {

        OutbreakAwarenessComponent awareness =
                human.getComponent(
                        OutbreakAwarenessComponent.class
                ).orElse(null);

        if (awareness != null && !previous.aware) {

            previous.aware = true;

            publish(
                    world,
                    human,
                    awareness.awarenessTime(),
                    EventCategory.OUTBREAK,
                    EventImportance.IMPORTANT,
                    "Became aware of the outbreak: "
                    + awareness.reason()
            );
        }

        boolean fleeing = human
                .getComponent(ThreatComponent.class)
                .map(ThreatComponent::isActivelyFleeing)
                .orElse(false);

        if (fleeing && !previous.fleeing) {

            publish(
                    world, human, time,
                    EventCategory.SURVIVAL,
                    EventImportance.NORMAL,
                    "Started fleeing from danger."
            );
        }

        if (!fleeing && previous.fleeing) {

            publish(
                    world, human, time,
                    EventCategory.SURVIVAL,
                    EventImportance.MINOR,
                    "Stopped actively fleeing."
            );
        }

        previous.fleeing = fleeing;
    }

    private void observeHealth(
            WorldState world,
            Entity human,
            Snapshot previous,
            long time
    ) {

        HealthComponent health = human
                .getComponent(HealthComponent.class)
                .orElse(null);

        if (health == null) {
            return;
        }

        if (health.isInfected()
                && !previous.infected) {

            previous.infected = true;

            InfectionComponent infection = human
                    .getComponent(InfectionComponent.class)
                    .orElse(null);

            long eventTime = infection == null
                    ? time
                    : infection.infectionTime();

            String source = infection == null
                    || infection.getSourceId().isEmpty()
                    ? ""
                    : " Source: Agent #"
                        + infection.getSourceId().getAsLong();

            publish(
                    world, human, eventTime,
                    EventCategory.OUTBREAK,
                    EventImportance.IMPORTANT,
                    "Became infected." + source
            );
        }

        double loss =
                previous.health - health.getHealth();

        if (health.isAlive() && loss >= 5) {

            publish(
                    world, human, time,
                    EventCategory.HEALTH,
                    EventImportance.NORMAL,
                    String.format(
                            Locale.ROOT,
                            "Lost %.1f health. Remaining: %.1f.",
                            loss,
                            health.getHealth()
                    )
            );
        }

        previous.health = health.getHealth();

        if (!health.isAlive() && !previous.dead) {

            previous.dead = true;

            DeathComponent death = human
                    .getComponent(DeathComponent.class)
                    .orElse(null);

            String cause = death == null
                    ? "Unknown cause"
                    : death.cause();

            publish(
                    world, human,
                    death == null
                            ? time
                            : death.simulationTime(),
                    EventCategory.LIFE,
                    EventImportance.CRITICAL,
                    "Died. Cause: " + cause
            );
        }

        ZombieComponent zombie = human
                .getComponent(ZombieComponent.class)
                .orElse(null);

        if (zombie != null
                && !previous.reanimated) {

            previous.reanimated = true;

            String variant = human
                    .getComponent(
                            ZombieVariantComponent.class
                    )
                    .map(component ->
                            component.variant().name())
                    .orElse("Unknown");

            publish(
                    world, human, time,
                    EventCategory.OUTBREAK,
                    EventImportance.IMPORTANT,
                    "Reanimated as " + display(variant) + "."
            );
        }

        if (zombie != null
                && !zombie.isActive()
                && !previous.destroyed) {

            previous.destroyed = true;

            publish(
                    world, human, time,
                    EventCategory.COMBAT,
                    EventImportance.IMPORTANT,
                    "Reanimated body was destroyed."
            );
        }
    }

    private void observeCombat(
            WorldState world,
            Entity human,
            Snapshot previous,
            long time
    ) {

        int kills = human
                .getComponent(CombatComponent.class)
                .map(CombatComponent::getKills)
                .orElse(0);

        if (kills > previous.kills) {

            int difference = kills - previous.kills;

            publish(
                    world, human, time,
                    EventCategory.COMBAT,
                    EventImportance.IMPORTANT,
                    "Destroyed " + difference
                    + (difference == 1
                            ? " zombie."
                            : " zombies.")
                    + " Total kills: " + kills + "."
            );
        }

        previous.kills = kills;
    }

    private void observeCommunication(
            WorldState world,
            Entity human,
            Snapshot previous,
            long time
    ) {

        CommunicationComponent communication = human
                .getComponent(CommunicationComponent.class)
                .orElse(null);

        if (communication == null) {
            return;
        }

        int received =
                communication.getWarningsReceived();

        int sent =
                communication.getWarningsSent();

        if (received > previous.warningsReceived) {

            publish(
                    world, human, time,
                    EventCategory.SOCIAL,
                    EventImportance.MINOR,
                    "Recorded "
                    + (received - previous.warningsReceived)
                    + " new or updated danger reports."
            );
        }

        if (sent > previous.warningsSent) {

            publish(
                    world, human, time,
                    EventCategory.SOCIAL,
                    EventImportance.MINOR,
                    "Shared "
                    + (sent - previous.warningsSent)
                    + " danger reports."
            );
        }

        previous.warningsReceived = received;

        previous.warningsSent = sent;
    }

    private void observeSupplies(
            WorldState world,
            Entity human,
            Snapshot previous,
            long time
    ) {

        SupplyDeliveryComponent delivery = human
                .getComponent(SupplyDeliveryComponent.class)
                .orElse(null);

        if (delivery == null) {
            return;
        }

        recordResourceChanges(
                world, human, time,
                delivery.getCollected(),
                previous.collected,
                "Collected"
        );

        recordResourceChanges(
                world, human, time,
                delivery.getDelivered(),
                previous.delivered,
                "Delivered"
        );
    }

    private void recordResourceChanges(
            WorldState world,
            Entity human,
            long time,
            Map<ResourceType, Integer> current,
            Map<ResourceType, Integer> previous,
            String action
    ) {

        for (var entry : current.entrySet()) {

            int oldAmount = previous.getOrDefault(
                    entry.getKey(), 0
            );

            int difference =
                    entry.getValue() - oldAmount;

            if (difference > 0) {

                publish(
                        world, human, time,
                        EventCategory.SURVIVAL,
                        EventImportance.NORMAL,
                        action + " "
                        + difference + " units of "
                        + display(entry.getKey().name())
                        + "."
                );
            }

            previous.put(
                    entry.getKey(),
                    entry.getValue()
            );
        }
    }

    private void observeResidence(
            WorldState world,
            Entity human,
            Snapshot previous,
            long time
    ) {

        if (previous.dead) {
            return;
        }

        Long current = human
                .getComponent(ResidenceComponent.class)
                .map(residence ->
                        residence.getPreferredShelterId()
                                .orElse(-1))
                .orElse(-1L);

        if (java.util.Objects.equals(
                current, previous.residenceId)) {

            return;
        }

        if (current >= 0) {

            String name = world.getEntity(current)
                    .flatMap(building ->
                            building.getComponent(
                                    BuildingComponent.class
                            ))
                    .map(BuildingComponent::name)
                    .orElse("Building");

            publish(
                    world, human, time,
                    EventCategory.SURVIVAL,
                    previous.residenceId == null
                            ? EventImportance.MINOR
                            : EventImportance.IMPORTANT,
                    "Assigned shelter: "
                    + name + " (#" + current + ")."
            );

        } else if (previous.residenceId != null
                && previous.residenceId >= 0) {

            publish(
                    world, human, time,
                    EventCategory.SURVIVAL,
                    EventImportance.IMPORTANT,
                    "Lost or abandoned assigned shelter."
            );
        }

        previous.residenceId = current;
    }

    private void publish(
            WorldState world,
            Entity human,
            long time,
            EventCategory category,
            EventImportance importance,
            String description
    ) {

        chronicle.publish(
                world,
                time,
                category,
                importance,
                description,
                human.getId()
        );
    }

    private String display(String value) {

        String result = value.replace('_', ' ')
                .toLowerCase(Locale.ROOT);

        return result.isEmpty()
                ? result
                : Character.toUpperCase(
                        result.charAt(0)
                ) + result.substring(1);
    }
}
