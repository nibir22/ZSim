package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.social.Relationship;
import com.zsim.core.world.WorldState;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

final class FamilySearchSystem {

    private static final double SIGHT_RANGE = 30;
    private static final double ARRIVAL_RANGE = 2;
    private static final long SHARED_JOURNEY_MEMORY = 120;

    private final BuildingVisibility visibility = new BuildingVisibility();

    void updateKnowledge(WorldState world, Entity human, long time, EventChronicle chronicle) {

        RelationshipComponent relationships = human.getComponent(RelationshipComponent.class)
                .orElse(null);
        PositionComponent position = human.getComponent(PositionComponent.class).orElse(null);
        if (relationships == null || position == null) {
            return;
        }

        FamilySearchComponent memory = human.getComponent(FamilySearchComponent.class)
                .orElseGet(() -> {
                    var created = new FamilySearchComponent();
                    human.addComponent(created);
                    return created;
                });

        visibility.initialize(world);
        boolean aware = human.hasComponent(OutbreakAwarenessComponent.class);
        ThreatComponent threat = human.getComponent(ThreatComponent.class).orElse(null);
        var previousLead = memory.getLead();
        FamilySearchComponent.Lead best = null;
        FamilySearchComponent.Lead retained = null;
        FamilySearchComponent.Journey previousJourney = memory.getJourney();
        FamilySearchComponent.Journey rememberedJourney = previousJourney;
        FamilySearchComponent.Journey bestJourney = null;

        for (Relationship relationship : relationships.getRelationships()) {
            boolean family = switch (relationship.getType()) {
                case PARENT, CHILD, PARTNER, SIBLING, GRANDPARENT, GRANDCHILD -> true;
                default -> false;
            };
            if (!family) {
                continue;
            }

            long id = relationship.getTargetId();
            Entity relative = world.getEntity(id).orElse(null);
            if (relative != null) {
                PositionComponent found = relative.getComponent(PositionComponent.class).orElse(null);
                boolean visible = found != null && distance(position, found) <= SIGHT_RANGE
                        && visibility.canSee(position.x(), position.y(), found.x(), found.y());

                if (!memory.knows(id) && (!aware || visible)) {
                    memory.rememberPlaces(id, aware ? List.of() : familiarPlaces(world, relative));
                }
                if (visible && memory.knows(id)) {
                    boolean wasCompanion = rememberedJourney != null && rememberedJourney.relativeId() == id;
                    if (wasCompanion) {
                        rememberedJourney = null;
                    }

                    boolean zombie = relative.getComponent(ZombieComponent.class).map(ZombieComponent::isActive)
                            .orElse(false);
                    boolean alive = !zombie && relative.getComponent(HealthComponent.class)
                            .map(HealthComponent::isAlive).orElse(false);
                    if (memory.observe(id, found, time, alive) && aware) {
                        recordReunion(world, human, relative, position, time, chronicle);
                    }

                    if (aware && zombie) {
                        avoidTurnedRelative(human, id, found, time, wasCompanion);
                    }
                    if (aware && alive && relationship.getAffinity() >= 0.5) {
                        var journey = seeJourney(world, relative, relationship.getAffinity(), time);
                        if (journey == null && wasCompanion && previousJourney.shelterId() >= 0
                                && visibility.buildingAt(found.x(), found.y()) == previousJourney.shelterId()) {
                            journey = previousJourney;
                        }
                        if (journey != null && (bestJourney == null || journey.affinity() > bestJourney.affinity()
                                || journey.affinity() == bestJourney.affinity()
                                && journey.relativeId() < bestJourney.relativeId())) {
                            bestJourney = journey;
                        }
                    }
                }
            }

            if (!aware || !memory.knows(id)) {
                continue;
            }

            if (relationship.getAffinity() >= 0.5 && memory.markSeparated(id, time)) {
                human.getComponent(PsychologyComponent.class)
                        .ifPresent(psychology -> psychology.changeStress(6 * relationship.getAffinity()));
            }

            for (PositionComponent place : memory.leads(id, time)) {
                var lead = new FamilySearchComponent.Lead(id, place, relationship.getAffinity());
                if (distance(position, place) <= ARRIVAL_RANGE) {
                    memory.checked(lead, time);
                    continue;
                }

                if (threat != null && threat.isDangerous(place.x(), place.y(), time)) {
                    continue;
                }

                if (previousLead != null && previousLead.relativeId() == id
                        && previousLead.position().equals(place)) {
                    retained = lead;
                    break;
                }

                if (best == null || lead.affinity() > best.affinity()) {
                    best = lead;
                }
                break;
            }
        }

        memory.setLead(retained == null ? best : retained);
        if (bestJourney == null && rememberedJourney != null
                && (time - rememberedJourney.seenAt() <= SHARED_JOURNEY_MEMORY
                        || followsEvacuationOrder(human, rememberedJourney))) {
            bestJourney = rememberedJourney;
        }
        memory.setJourney(bestJourney);
    }

    private boolean followsEvacuationOrder(Entity human, FamilySearchComponent.Journey journey) {
        return journey.exit() != null && human.getComponent(EvacuationOrder.class)
                .map(order -> order.exit().equals(journey.exit())).orElse(false);
    }

    private FamilySearchComponent.Journey seeJourney(WorldState world, Entity relative, double affinity, long time) {
        if (!relative.hasComponent(OutbreakAwarenessComponent.class)
                || relative.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(0) < 13) {
            return null;
        }

        ActivityType activity = relative.getComponent(ActivityComponent.class)
                .map(ActivityComponent::getIntendedActivity).orElse(ActivityType.IDLE);
        var evacuation = relative.getComponent(EvacuationOrder.class).orElse(null);
        if (activity == ActivityType.EVACUATING && evacuation != null) {
            var exit = evacuation.exit();
            return new FamilySearchComponent.Journey(relative.getId(), exit.position(world.getTileMap()),
                    -1, time, affinity, exit);
        }

        MovementComponent movement = relative.getComponent(MovementComponent.class).orElse(null);
        if (movement == null || !movement.hasDestination()
                || activity != ActivityType.SEEKING_SHELTER && activity != ActivityType.TRAVELLING) {
            return null;
        }

        PositionComponent destination = new PositionComponent(movement.getDestinationX(), movement.getDestinationY());
        long shelterId = visibility.buildingAt(destination.x(), destination.y());
        if (shelterId < 0 || activity == ActivityType.TRAVELLING
                && relative.getComponent(ResidenceComponent.class)
                        .map(residence -> residence.getPreferredShelterId().orElse(-1) != shelterId).orElse(true)) {
            return null;
        }
        return new FamilySearchComponent.Journey(relative.getId(), destination, shelterId, time, affinity, null);
    }

    private void avoidTurnedRelative(Entity human, long id, PositionComponent position, long time, boolean companion) {
        ThreatComponent threat = human.getComponent(ThreatComponent.class).orElseGet(() -> {
            var created = new ThreatComponent();
            human.addComponent(created);
            return created;
        });
        threat.rememberDanger(position.x(), position.y(), time);
        ActivityComponent activity = human.getComponent(ActivityComponent.class).orElse(null);
        if (companion && activity != null && activity.getIntendedActivity() == ActivityType.FOLLOWING_FAMILY) {
            human.getComponent(MovementComponent.class).ifPresent(MovementComponent::clearDestination);
            human.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
            human.removeComponent(EvacuationOrder.class);
            threat.observe(id, time);
            activity.setIntendedActivity(ActivityType.FLEEING);
            activity.setCurrentActivity(ActivityType.FLEEING);
        }
    }

    private void recordReunion(
            WorldState world, Entity human, Entity relative, PositionComponent position,
            long time, EventChronicle chronicle
    ) {
        relieveStress(human);
        FamilySearchComponent otherMemory = relative.getComponent(FamilySearchComponent.class).orElse(null);
        if (relative.hasComponent(OutbreakAwarenessComponent.class) && otherMemory != null
                && otherMemory.knows(human.getId())
                && otherMemory.observe(human.getId(), position, time, true)) {
            relieveStress(relative);
        }

        chronicle.publish(world, time, EventCategory.SOCIAL, EventImportance.IMPORTANT,
                name(human) + " reunited with " + name(relative) + " after being separated.",
                human.getId(), relative.getId());
    }

    private void relieveStress(Entity human) {
        human.getComponent(PsychologyComponent.class).ifPresent(psychology -> psychology.changeStress(-10));
    }

    private String name(Entity human) {
        return human.getComponent(HumanComponent.class).map(HumanComponent::getFullName)
                .orElse("Agent #" + human.getId());
    }

    private List<PositionComponent> familiarPlaces(WorldState world, Entity relative) {
        long home = relative.getComponent(ResidenceComponent.class)
                .map(ResidenceComponent::getOriginalBuildingId).orElse(-1L);
        OccupationComponent occupation = relative.getComponent(OccupationComponent.class).orElse(null);
        long work = occupation == null ? -1 : occupation.getWorkplaceId().orElse(-1);

        return Stream.of(home, work).distinct()
                .map(id -> world.getEntity(id).orElse(null))
                .filter(Objects::nonNull)
                .map(this::buildingCenter)
                .filter(Objects::nonNull)
                .toList();
    }

    private PositionComponent buildingCenter(Entity building) {
        PositionComponent position = building.getComponent(PositionComponent.class).orElse(null);
        BuildingComponent footprint = building.getComponent(BuildingComponent.class).orElse(null);
        return position == null || footprint == null ? null : new PositionComponent(
                position.x() + footprint.width() / 2, position.y() + footprint.height() / 2);
    }

    private double distance(PositionComponent a, PositionComponent b) {
        return Math.hypot(a.x() - b.x(), a.y() - b.y());
    }
}
