package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.residence.ResidenceSystem;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.survival.SurvivalConfig;
import com.zsim.core.traits.TraitModifier;
import com.zsim.core.world.WorldState;

import java.util.List;
import java.util.OptionalLong;

public final class SurvivalNeedsSystem {

    public void update(
            WorldState world,
            List<Entity> humans,
            long simulationTime
    ) {

        for (Entity human : humans) {

            updateHuman(world, human, simulationTime);
        }
    }

    private void updateHuman(
            WorldState world,
            Entity human,
            long simulationTime
    ) {

        HealthComponent health = human
                .getComponent(HealthComponent.class)
                .orElse(null);

        NeedsComponent needs = human
                .getComponent(NeedsComponent.class)
                .orElse(null);

        if (health == null
                || needs == null
                || !health.isAlive()) {

            return;
        }

        ActivityType activity = human
                .getComponent(ActivityComponent.class)
                .map(ActivityComponent::getCurrentActivity)
                .orElse(ActivityType.IDLE);

        double fatigueMultiplier = switch (activity) {

            case SLEEPING -> 0.0;

            case TRAVELLING, SEARCHING_FOR_FAMILY, FOLLOWING_FAMILY, EVACUATING ->
                    SurvivalConfig.TRAVEL_FATIGUE_MULTIPLIER;

            case WORKING ->
                    SurvivalConfig.WORK_FATIGUE_MULTIPLIER;

            default -> 1.0;
        };

        // This system is evaluated once per simulated minute.
        needs.update(60, fatigueMultiplier);

        if (activity == ActivityType.SLEEPING) {

            recoverFromSleep(human, needs);
        }

        if (needs.getHunger()
                >= SurvivalConfig.EAT_THRESHOLD) {

            if (consumeResource(
                    world, human, ResourceType.FOOD
            )) {

                needs.satisfyHunger(
                        SurvivalConfig.FOOD_RECOVERY
                );
            }
        }

        if (needs.getThirst()
                >= SurvivalConfig.DRINK_THRESHOLD) {

            if (consumeResource(
                    world, human, ResourceType.WATER
            )) {

                needs.satisfyThirst(
                        SurvivalConfig.WATER_RECOVERY
                );
            }
        }

        health.advanceWounds(simulationTime);
        if (!health.isAlive()) {
            handleDeath(world, human, simulationTime, "Wound complications");
            return;
        }

        applySurvivalDamage(
                world,
                human,
                needs,
                health,
                simulationTime
        );
    }

    private void recoverFromSleep(
            Entity human,
            NeedsComponent needs
    ) {

        double sleepQuality = human
                .getComponent(TraitComponent.class)
                .map(traits ->
                        traits.getModifier(
                                TraitModifier.SLEEP_QUALITY
                        ))
                .orElse(1.0);

        needs.recoverFatigue(
                SurvivalConfig.SLEEP_RECOVERY
                        * sleepQuality
        );
    }

    private boolean consumeResource(
            WorldState world,
            Entity human,
            ResourceType resource
    ) {

        InventoryComponent personalInventory = human
                .getComponent(InventoryComponent.class)
                .orElse(null);

        // First use personal supplies.
        if (personalInventory != null
                && personalInventory.remove(
                        resource, 1
                ) == 1) {

            return true;
        }

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElse(null);

        if (residence == null) {
            return false;
        }

        // Try the temporary shelter first.
        if (consumeFromBuilding(
                world,
                human,
                residence.getTemporaryShelterId(),
                resource
        )) {

            return true;
        }

        // Otherwise try the current residence.
        return consumeFromBuilding(
                world,
                human,
                residence.getCurrentBuildingId(),
                resource
        );
    }

    private boolean consumeFromBuilding(
            WorldState world,
            Entity human,
            OptionalLong buildingId,
            ResourceType resource
    ) {

        if (buildingId.isEmpty()) {
            return false;
        }

        Entity building = world
                .getEntity(buildingId.getAsLong())
                .orElse(null);

        if (building == null) {
            return false;
        }

        boolean usable = building
                .getComponent(
                        StructuralIntegrityComponent.class
                )
                .map(integrity ->
                        integrity.getIntegrity() >= 40)
                .orElse(false);

        if (!usable || !isInside(human, building)) {
            return false;
        }

        // Ensure that the human is a registered occupant.
        BuildingOccupancyComponent occupancy = building
                .getComponent(
                        BuildingOccupancyComponent.class
                )
                .orElse(null);

        if (occupancy == null
                || (!occupancy.hasResident(human.getId())
                && !occupancy.hasTemporaryOccupant(
                        human.getId()
                ))) {

            return false;
        }

        InventoryComponent inventory = building
                .getComponent(InventoryComponent.class)
                .orElse(null);

        return inventory != null
                && inventory.remove(resource, 1) == 1;
    }

    private boolean isInside(
            Entity human,
            Entity building
    ) {

        PositionComponent humanPosition = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        PositionComponent buildingPosition = building
                .getComponent(PositionComponent.class)
                .orElse(null);

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElse(null);

        if (humanPosition == null
                || buildingPosition == null
                || structure == null) {

            return false;
        }

        return humanPosition.x() >= buildingPosition.x()
                && humanPosition.x() <
                        buildingPosition.x() + structure.width()
                && humanPosition.y() >= buildingPosition.y()
                && humanPosition.y() <
                        buildingPosition.y() + structure.height();
    }

    private void applySurvivalDamage(
            WorldState world,
            Entity human,
            NeedsComponent needs,
            HealthComponent health,
            long simulationTime
    ) {

        double damage = 0;

        String cause = "";
        int criticalNeeds = 0;

        if (needs.isStarving()) {

            damage += SurvivalConfig.STARVATION_DAMAGE;

            cause = "Starvation";
            criticalNeeds++;
        }

        if (needs.isDehydrated()) {

            damage += SurvivalConfig.DEHYDRATION_DAMAGE;

            cause = "Dehydration";
            criticalNeeds++;
        }

        if (needs.isExhausted()) {

            damage += SurvivalConfig.EXHAUSTION_DAMAGE;

            cause = "Exhaustion";
            criticalNeeds++;
        }

        if (damage <= 0) {
            return;
        }

        health.damage(damage);

        if (!health.isAlive()) {

            if (criticalNeeds > 1) {
                cause = "Multiple unmet survival needs";
            }

            handleDeath(
                    world,
                    human,
                    simulationTime,
                    cause
            );
        }
    }

    private void handleDeath(
            WorldState world,
            Entity human,
            long simulationTime,
            String cause
    ) {

        if (human.hasComponent(DeathComponent.class)) {
            return;
        }

        human.addComponent(
                new DeathComponent(
                        simulationTime,
                        cause
                )
        );

        human.getComponent(MovementComponent.class)
                .ifPresent(
                        MovementComponent::clearDestination
                );

        human.getComponent(NavigationComponent.class)
                .ifPresent(
                        NavigationComponent::clear
                );

        human.getComponent(ActivityComponent.class)
                .ifPresent(activity -> {

                    activity.setCurrentActivity(
                            ActivityType.IDLE
                    );

                    activity.setIntendedActivity(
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
                simulationTime,
                "Death"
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
    }
}
