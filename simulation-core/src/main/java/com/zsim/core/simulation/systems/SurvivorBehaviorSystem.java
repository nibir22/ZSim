package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.ai.utility.SurvivorAction;
import com.zsim.core.ai.utility.SurvivorUtilityAI;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.skills.SkillType;
import com.zsim.core.survival.Farming;
import com.zsim.core.survival.MedicalCare;
import com.zsim.core.survival.SupplyAssessment;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.navigation.Pathfinder;
import com.zsim.core.residence.ResidenceSystem;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import java.util.List;
import java.util.OptionalLong;

public final class SurvivorBehaviorSystem {

    private static final double SLEEP_THRESHOLD = 65;
    private static final double WAKE_THRESHOLD = 20;

    private final Pathfinder pathfinder =
            new Pathfinder();

    private final ScavengingSystem scavenging =
            new ScavengingSystem();

    private final ShelterSeekingSystem shelterSeeking =
            new ShelterSeekingSystem();

    private final BiteIsolationSystem biteIsolation = new BiteIsolationSystem();

    private final FamilySearchSystem familySearch = new FamilySearchSystem();

    private final SurvivorUtilityAI utilityAI =
            new SurvivorUtilityAI();

    private final SupplyDeliverySystem supplyDelivery =
            new SupplyDeliverySystem();

    private final EventChronicle chronicle;

    public SurvivorBehaviorSystem() {
        this(new EventChronicle());
    }

    public SurvivorBehaviorSystem(EventChronicle chronicle) {
        this.chronicle = chronicle;
    }

    public void update(
            WorldState world,
            List<Entity> humans,
            long time
    ) {

        shelterSeeking.beginDecisionBatch();
        for (Entity human : humans) {

            boolean aware = human.hasComponent(
                    OutbreakAwarenessComponent.class
            );

            boolean alive = human
                    .getComponent(HealthComponent.class)
                    .map(HealthComponent::isAlive)
                    .orElse(false);

            if (!alive) {
                continue;
            }

            familySearch.updateKnowledge(world, human, time, chronicle);

            if (aware) {
                biteIsolation.observeOwnWounds(human, time);
                updateHuman(world, human, time);
            }
        }
    }

    private void updateHuman(
            WorldState world,
            Entity human,
            long time
    ) {

        ActivityComponent activity = human
                .getComponent(ActivityComponent.class)
                .orElse(null);

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElse(null);

        NavigationComponent navigation = human
                .getComponent(NavigationComponent.class)
                .orElse(null);

        if (activity == null
                || position == null
                || movement == null
                || navigation == null) {

            return;
        }

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        boolean fighting = human
                .getComponent(CombatComponent.class)
                .map(CombatComponent::isFighting)
                .orElse(false);

        DecisionComponent decision =
                utilityAI.evaluate(world, human, time);

        if (fighting
                || (threat != null
                && threat.isActivelyFleeing())) {

            cancelScavenging(human);

            human.getComponent(ShelterSeekingComponent.class)
                    .ifPresent(ShelterSeekingComponent::clear);
            human.removeComponent(EvacuationOrder.class);

            return;
        }

        boolean travellingToShelter = human
                .getComponent(ShelterSeekingComponent.class)
                .map(ShelterSeekingComponent::hasTarget)
                .orElse(false);

        if (travellingToShelter) {

            cancelScavenging(human);

            if (shelterSeeking.updateInDecisionBatch(world, human, time)) {
                return;
            }
        }

        if (threat != null
                && threat.isTakingRefuge()) {

            cancelScavenging(human);

            if (movement.hasDestination()) {
                return;
            }

            if (shelterSeeking.updateInDecisionBatch(world, human, time)) {
                return;
            }

            if (time < threat.getRefugeUntil()
                    || threat.isDangerous(
                            position.x(),
                            position.y(),
                            time
                    )) {

                return;
            }

            // Do not wait for the former workplace
            // to become safe. Employment is irrelevant.
            threat.resumeNormal();
        }

        // Finish transporting collected resources before
        // starting another ordinary scavenging trip.
        if (supplyDelivery.update(world, human, time)) {
            return;
        }

        decision = utilityAI.evaluate(
                world, human, time
        );

        SurvivorAction selected =
                decision.getSelectedAction();

        if (selected == SurvivorAction.TREAT_INJURY && treatInjury(world, human, time)) {
            cancelScavenging(human);
            stop(human);
            setActivity(activity, ActivityType.TREATING_INJURY);
            return;
        }

        boolean alreadyIsolating = activity.getIntendedActivity() == ActivityType.ISOLATING;
        if (selected == SurvivorAction.ISOLATE && biteIsolation.isolate(
                world, human, position, movement, navigation, activity, threat, time)) {
            cancelScavenging(human);
            if (!alreadyIsolating) {
                String name = human.getComponent(HumanComponent.class)
                        .map(HumanComponent::getFullName).orElse("Agent #" + human.getId());
                chronicle.publish(world, time, EventCategory.HEALTH, EventImportance.NORMAL,
                        name + " chose to isolate after a bite.", human.getId());
            }
            return;
        }

        if (alreadyIsolating) {
            stop(human);
            setActivity(activity, ActivityType.IDLE);
        }

        if (selected == SurvivorAction.EVACUATE) {
            var exit = EvacuationSystem.chooseExit(world, human, time);
            if (exit != null) {
                cancelScavenging(human);
                EvacuationSystem.begin(world, human, exit);
                setActivity(activity, ActivityType.EVACUATING);
                return;
            }
        }
        if (activity.getIntendedActivity() == ActivityType.EVACUATING) {
            human.removeComponent(EvacuationOrder.class);
            stop(human);
            setActivity(activity, ActivityType.IDLE);
        }

        if (selected == SurvivorAction.FARM && workOnFarm(world, human, time)) {
            cancelScavenging(human);
            stop(human);
            setActivity(activity, ActivityType.FARMING);
            return;
        }

        boolean activeScavenging = human
                .getComponent(ScavengingComponent.class)
                .map(ScavengingComponent::isActive)
                .orElse(false);

        double fatigue = human
                .getComponent(NeedsComponent.class)
                .map(NeedsComponent::getFatigue)
                .orElse(0.0);

        boolean exhausted = human
                .getComponent(StaminaComponent.class)
                .map(StaminaComponent::isExhausted)
                .orElse(false);

        boolean urgentRecovery =
                fatigue >= 80 || exhausted;

        if (urgentRecovery && activeScavenging) {

            cancelScavenging(human);

            stop(human);
        }

        if (!urgentRecovery && !activeScavenging
                && followFamilyJourney(world, human, position, movement, navigation, activity, threat, time)) {
            return;
        }
        if (activity.getIntendedActivity() == ActivityType.FOLLOWING_FAMILY) {
            human.removeComponent(EvacuationOrder.class);
            stop(human);
            setActivity(activity, ActivityType.IDLE);
        }

        if (!urgentRecovery && !activeScavenging && selected == SurvivorAction.FIND_FAMILY
                && followFamilyLead(world, human, activity, movement, navigation, time)) {
            return;
        }

        if (activity.getIntendedActivity() == ActivityType.SEARCHING_FOR_FAMILY) {
            stop(human);
            setActivity(activity, ActivityType.IDLE);
        }

        boolean wantsScavenging =
                selected == SurvivorAction.SCAVENGE
                || selected == SurvivorAction.BARRICADE
                || activeScavenging && !urgentRecovery;

        if (!urgentRecovery
                && wantsScavenging
                && scavenging.hasSupplyObjective(
                        world, human, time
                )) {

            if (scavenging.update(world, human, time)) {
                return;
            }

            if (supplyDelivery.update(world, human, time)) {
                return;
            }
        }

        Entity home = findSafeResidence(
                world, human, threat, time
        );

        if (home == null) {

            if (shelterSeeking.updateInDecisionBatch(world, human, time)) {
                return;
            }

            stop(human);

            setActivity(
                    activity,
                    ActivityType.SEEKING_SHELTER
            );

            return;
        }

        PositionComponent origin = home
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent structure = home
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        boolean inside =
                position.x() >= origin.x()
                && position.x() <
                        origin.x() + structure.width()
                && position.y() >= origin.y()
                && position.y() <
                        origin.y() + structure.height();

        if (inside) {

            stop(human);

            SurvivorAction objective =
                    decision.getSelectedAction();

            double fatigueAtHome = human
                    .getComponent(NeedsComponent.class)
                    .map(NeedsComponent::getFatigue)
                    .orElse(0.0);

            double staminaAtHome = human
                    .getComponent(StaminaComponent.class)
                    .map(StaminaComponent::getStamina)
                    .orElse(100.0);

            if (objective == SurvivorAction.SLEEP
                    && fatigueAtHome >= 45) {

                setActivity(
                        activity,
                        ActivityType.SLEEPING
                );

            } else if (objective == SurvivorAction.REST
                    && staminaAtHome < 65) {

                setActivity(
                        activity,
                        ActivityType.RESTING
                );

            } else {

                rest(human, activity);
            }

            return;
        }

        int age = human
                .getComponent(HumanComponent.class)
                .map(HumanComponent::age)
                .orElse(0);

        if (age < 3) {

            stop(human);

            setActivity(activity, ActivityType.IDLE);

            return;
        }

        double x = origin.x() + structure.width() / 2;
        double y = origin.y() + structure.height() / 2;

        boolean existingOrder =
                movement.hasDestination()
                && Math.hypot(
                        movement.getDestinationX() - x,
                        movement.getDestinationY() - y
                ) < 0.01;

        if (existingOrder
                && routeIsSafe(
                        world.getTileMap(),
                        navigation.getRemainingPath(),
                        threat,
                        time
                )) {

            setActivity(
                    activity,
                    ActivityType.TRAVELLING
            );

            return;
        }

        stop(human);

        TileMap map = world.getTileMap();

        GridPoint start = toGrid(
                map, position.x(), position.y()
        );

        GridPoint goal = toGrid(map, x, y);

        if (!walkable(map, start)
                || !walkable(map, goal)) {

            setActivity(
                    activity,
                    ActivityType.SEEKING_SHELTER
            );

            return;
        }

        List<GridPoint> path = start.equals(goal)
                ? List.of()
                : pathfinder.findPath(map, start, goal);

        if ((!start.equals(goal) && path.isEmpty())
                || !routeIsSafe(
                        map, path, threat, time
                )) {

            setActivity(
                    activity,
                    ActivityType.SEEKING_SHELTER
            );

            return;
        }

        if (!path.isEmpty()) {

            navigation.setPath(
                    path.getFirst().equals(start)
                            ? path.subList(1, path.size())
                            : path
            );
        }

        movement.setDestination(x, y);

        activity.setIntendedActivity(
                ActivityType.SEEKING_SHELTER
        );

        activity.setCurrentActivity(
                ActivityType.TRAVELLING
        );
    }

    private boolean followFamilyJourney(
            WorldState world, Entity human, PositionComponent position, MovementComponent movement,
            NavigationComponent navigation, ActivityComponent activity, ThreatComponent threat, long time
    ) {
        var journey = human.getComponent(FamilySearchComponent.class)
                .map(FamilySearchComponent::getJourney).orElse(null);
        if (journey == null || human.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(0) < 3) {
            return false;
        }
        PositionComponent destination = journey.destination();
        if (threat != null && threat.isDangerous(destination.x(), destination.y(), time)
                || !walkable(world.getTileMap(), toGrid(world.getTileMap(), destination.x(), destination.y()))) {
            return false;
        }
        if (journey.exit() != null) {
            EvacuationSystem.begin(world, human, journey.exit());
            setActivity(activity, ActivityType.FOLLOWING_FAMILY);
            return true;
        }

        human.removeComponent(EvacuationOrder.class);
        if (Math.hypot(position.x() - destination.x(), position.y() - destination.y()) <= 2) {
            new ResidenceSystem(world).assignTemporaryShelter(human.getId(), journey.shelterId());
            return false;
        }
        if (!movement.hasDestination() || Math.hypot(movement.getDestinationX() - destination.x(),
                movement.getDestinationY() - destination.y()) > 0.01) {
            navigation.clear();
            movement.setDestination(destination.x(), destination.y());
        }
        setActivity(activity, ActivityType.FOLLOWING_FAMILY);
        return true;
    }

    private boolean followFamilyLead(
            WorldState world, Entity human, ActivityComponent activity,
            MovementComponent movement, NavigationComponent navigation, long time
    ) {

        var memory = human.getComponent(FamilySearchComponent.class).orElseThrow();
        var lead = memory.getLead();
        var destination = lead.position();
        boolean searching = activity.getIntendedActivity() == ActivityType.SEARCHING_FOR_FAMILY;

        boolean sameDestination = searching
                && movement.getDestinationX() == destination.x()
                && movement.getDestinationY() == destination.y();

        if (sameDestination && movement.hasDestination()) {
            return true;
        }

        var goal = toGrid(world.getTileMap(), destination.x(), destination.y());
        boolean abandoned = sameDestination && !movement.hasDestination();
        if (abandoned || !walkable(world.getTileMap(), goal)) {
            memory.checked(lead, time);
            return false;
        }

        navigation.clear();
        movement.setDestination(destination.x(), destination.y());
        setActivity(activity, ActivityType.SEARCHING_FOR_FAMILY);
        return true;
    }

    private boolean treatInjury(WorldState world, Entity human, long time) {
        InventoryComponent inventory = human.getComponent(InventoryComponent.class).orElseThrow();
        HealthComponent health = human.getComponent(HealthComponent.class).orElseThrow();
        double firstAid = human.getComponent(SkillComponent.class)
                .map(skills -> skills.getLevel(SkillType.FIRST_AID)).orElse(0.0);

        ResourceType treatment = MedicalCare.availableTreatment(health, inventory, time);
        if (treatment == null) {
            return false;
        }

        String action = switch (treatment) {
            case BANDAGES -> health.treatWound(time, 0.25 + 0.5 * firstAid / 100) ? "bandaged a wound" : null;
            case ANTIBIOTICS -> health.treatWoundComplication() ? "treated a wound complication" : null;
            case DISINFECTANT -> health.disinfectWound() ? "disinfected a wound" : null;
            case PAINKILLERS -> health.applyPainRelief(time) ? "took a painkiller" : null;
            default -> null;
        };
        if (action == null) {
            return false;
        }

        inventory.remove(treatment, 1);
        String name = human.getComponent(HumanComponent.class)
                .map(HumanComponent::getFullName).orElse("Agent #" + human.getId());
        chronicle.publish(world, time, EventCategory.HEALTH, EventImportance.NORMAL,
                name + " " + action + ".", human.getId());
        return true;
    }

    private boolean workOnFarm(WorldState world, Entity human, long time) {
        var work = Farming.select(world, human, time, SupplyAssessment.assess(world, human).foodDays());
        if (work == null) {
            return false;
        }
        Entity shelter = work.farm();
        FarmComponent farm = shelter.getComponent(FarmComponent.class).orElseThrow();
        InventoryComponent stock = shelter.getComponent(InventoryComponent.class).orElseThrow();
        String description;
        if (work.task() == Farming.Task.PLANT) {
            if (!farm.plant(stock, time, work.agriculture())) {
                return false;
            }
            description = " planted a crop at building #";
        } else {
            int food = farm.harvest(stock, time);
            if (food == 0) {
                return false;
            }
            description = " harvested " + food + " food at building #";
        }

        chronicle.publish(world, time, EventCategory.SURVIVAL, EventImportance.IMPORTANT,
                "Agent #" + human.getId() + description + shelter.getId() + ".", human.getId());
        return true;
    }

    private void rest(
            Entity human,
            ActivityComponent activity
    ) {

        double fatigue = human
                .getComponent(NeedsComponent.class)
                .map(NeedsComponent::getFatigue)
                .orElse(0.0);

        boolean alreadySleeping =
                activity.getCurrentActivity()
                        == ActivityType.SLEEPING;

        boolean shouldSleep =
                fatigue >= SLEEP_THRESHOLD
                || (alreadySleeping
                && fatigue > WAKE_THRESHOLD);

        StaminaComponent stamina = human
                .getComponent(StaminaComponent.class)
                .orElse(null);

        boolean shouldRest = stamina != null
                && (stamina.isExhausted()
                || stamina.getStamina() < 30
                || (activity.getCurrentActivity()
                        == ActivityType.RESTING
                    && stamina.getStamina() < 65));

        setActivity(
                activity,
                shouldSleep
                        ? ActivityType.SLEEPING
                        : shouldRest
                            ? ActivityType.RESTING
                            : ActivityType.RECREATION
        );
    }

    private Entity findSafeResidence(
            WorldState world,
            Entity human,
            ThreatComponent threat,
            long time
    ) {

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElse(null);

        if (residence == null) {
            return null;
        }

        Entity shelter = resolveSafeBuilding(
                world,
                residence.getTemporaryShelterId(),
                threat,
                time
        );

        if (shelter != null) {
            return shelter;
        }

        return resolveSafeBuilding(
                world,
                residence.getCurrentBuildingId(),
                threat,
                time
        );
    }

    private Entity resolveSafeBuilding(
            WorldState world,
            OptionalLong id,
            ThreatComponent threat,
            long time
    ) {

        if (id.isEmpty()) {
            return null;
        }

        Entity building = world
                .getEntity(id.getAsLong())
                .orElse(null);

        if (building == null) {
            return null;
        }

        PositionComponent origin = building
                .getComponent(PositionComponent.class)
                .orElse(null);

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElse(null);

        boolean habitable = building
                .getComponent(StructuralIntegrityComponent.class)
                .map(integrity ->
                        integrity.getIntegrity() >= 40)
                .orElse(false);

        if (!habitable
                || origin == null
                || structure == null) {

            return null;
        }

        if (threat != null) {

            for (var memory : threat.getMemories()) {

                if (time - memory.observedTime()
                        >= ThreatComponent.MEMORY_DURATION) {

                    continue;
                }

                double closestX = Math.max(
                        origin.x(),
                        Math.min(
                                memory.x(),
                                origin.x() + structure.width()
                        )
                );

                double closestY = Math.max(
                        origin.y(),
                        Math.min(
                                memory.y(),
                                origin.y() + structure.height()
                        )
                );

                if (Math.hypot(
                        memory.x() - closestX,
                        memory.y() - closestY
                ) < ThreatComponent.DANGER_RADIUS) {

                    return null;
                }
            }
        }

        return building;
    }

    private boolean routeIsSafe(
            TileMap map,
            List<GridPoint> path,
            ThreatComponent threat,
            long time
    ) {

        if (threat == null) {
            return true;
        }

        for (GridPoint point : path) {

            double x = (point.x() + 0.5)
                    * map.getTileSize();

            double y = (point.y() + 0.5)
                    * map.getTileSize();

            if (threat.isDangerous(x, y, time)) {
                return false;
            }
        }

        return true;
    }

    private boolean walkable(
            TileMap map,
            GridPoint point
    ) {

        return map.isInside(point.x(), point.y())
                && map.getTerrain(point.x(), point.y())
                        .isWalkable();
    }

    private GridPoint toGrid(
            TileMap map,
            double x,
            double y
    ) {

        return new GridPoint(
                (int) Math.floor(x / map.getTileSize()),
                (int) Math.floor(y / map.getTileSize())
        );
    }

    private void cancelScavenging(Entity human) {

        human.getComponent(ScavengingComponent.class)
                .ifPresent(ScavengingComponent::cancel);
    }

    private void setActivity(
            ActivityComponent activity,
            ActivityType type
    ) {

        activity.setIntendedActivity(type);
        activity.setCurrentActivity(type);
    }

    private void stop(Entity human) {

        human.getComponent(MovementComponent.class)
                .ifPresent(MovementComponent::clearDestination);

        human.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);
    }
}
