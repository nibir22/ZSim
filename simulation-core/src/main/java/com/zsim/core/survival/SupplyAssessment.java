package com.zsim.core.survival;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.world.WorldState;

public final class SupplyAssessment {

    public static final double FOOD_PER_DAY = 0.9;
    public static final double WATER_PER_DAY = 2.26;

    public record Assessment(
            int occupants,
            int personalFood,
            int personalWater,
            int storedFood,
            int storedWater,
            double desiredDays,
            int desiredFood,
            int desiredWater
    ) {

        public int foodDeficit() {

            return Math.max(
                    0,
                    desiredFood - personalFood - storedFood
            );
        }

        public int waterDeficit() {

            return Math.max(
                    0,
                    desiredWater - personalWater - storedWater
            );
        }

        public double foodDays() {

            return (personalFood + storedFood)
                    / (occupants * FOOD_PER_DAY);
        }

        public double waterDays() {

            return (personalWater + storedWater)
                    / (occupants * WATER_PER_DAY);
        }

        public double foodPressure() {

            return foodDeficit()
                    / (double) Math.max(1, desiredFood);
        }

        public double waterPressure() {

            return waterDeficit()
                    / (double) Math.max(1, desiredWater);
        }
    }

    private SupplyAssessment() {
    }

    public static Assessment assess(
            WorldState world,
            Entity human
    ) {

        Entity shelter = shelter(world, human);

        InventoryComponent personal = human
                .getComponent(InventoryComponent.class)
                .orElse(null);

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        boolean atHome = shelter != null
                && position != null
                && inside(position, shelter);

        InventoryComponent stored = atHome
                ? shelter.getComponent(
                        InventoryComponent.class
                ).orElse(null)
                : null;

        int occupants = 1;

        if (atHome) {

            BuildingOccupancyComponent occupancy = shelter
                    .getComponent(BuildingOccupancyComponent.class)
                    .orElse(null);

            if (occupancy != null) {

                occupants = Math.max(
                        1,
                        occupancy.getResidentCount()
                        + occupancy.getTemporaryOccupantCount()
                );
            }
        }

        double cautiousness = personality(
                human,
                PersonalityAttribute.CAUTIOUSNESS
        );

        double discipline = personality(
                human,
                PersonalityAttribute.DISCIPLINE
        );

        double selfishness = personality(
                human,
                PersonalityAttribute.SELFISHNESS
        );

        double desiredDays =
                2.0
                + cautiousness * 1.5
                + discipline
                + selfishness * 0.5;

        return new Assessment(
                occupants,
                amount(personal, ResourceType.FOOD),
                amount(personal, ResourceType.WATER),
                amount(stored, ResourceType.FOOD),
                amount(stored, ResourceType.WATER),
                desiredDays,
                (int) Math.ceil(
                        occupants * FOOD_PER_DAY * desiredDays
                ),
                (int) Math.ceil(
                        occupants * WATER_PER_DAY * desiredDays
                )
        );
    }

    public static int shelterDailyWater(Entity building) {
        int occupants = building.getComponent(BuildingOccupancyComponent.class)
                .map(BuildingOccupancyComponent::getTotalOccupancy).orElse(1);
        return (int) Math.ceil(Math.max(1, occupants) * WATER_PER_DAY);
    }

    public static boolean needsWaterTreatmentSupplies(Entity human, Entity shelter) {
        if (shelter == null || shelter.getComponent(WaterSupplyComponent.class).map(WaterSupplyComponent::well).orElse(false)
                || !shelter.getComponent(RainCatchmentComponent.class).map(RainCatchmentComponent::hasWaterToTreat).orElse(false)) {
            return false;
        }
        PositionComponent position = human.getComponent(PositionComponent.class).orElse(null);
        InventoryComponent stored = shelter.getComponent(InventoryComponent.class).orElse(null);
        InventoryComponent personal = human.getComponent(InventoryComponent.class).orElse(null);
        return position != null && inside(position, shelter) && stored != null && personal != null
                && !stored.has(ResourceType.WATER, shelterDailyWater(shelter))
                && !stored.has(ResourceType.DISINFECTANT, 1) && !personal.has(ResourceType.DISINFECTANT, 1)
                && CarryingCapacity.unitsThatFit(human, personal, ResourceType.DISINFECTANT) > 0;
    }

    public static ResourceType missingGeneratorSupply(Entity human, Entity shelter) {
        if (shelter == null) {
            return null;
        }
        BuildingPowerComponent power = shelter.getComponent(BuildingPowerComponent.class).orElse(null);
        ResourceType resource = power == null ? null : power.requestedResource();
        if (resource == null) {
            return null;
        }
        PositionComponent position = human.getComponent(PositionComponent.class).orElse(null);
        InventoryComponent stored = shelter.getComponent(InventoryComponent.class).orElse(null);
        InventoryComponent personal = human.getComponent(InventoryComponent.class).orElse(null);
        return position != null && inside(position, shelter) && stored != null && !stored.has(resource, 1)
                && personal != null && CarryingCapacity.unitsThatFit(human, personal, resource) > 0
                ? resource : null;
    }

    public static Entity shelter(
            WorldState world,
            Entity human
    ) {

        return human
                .getComponent(ResidenceComponent.class)
                .map(residence -> world
                        .getEntity(
                                residence.getPreferredShelterId()
                                        .orElse(-1)
                        )
                        .orElse(null))
                .orElse(null);
    }

    public static boolean inside(
            PositionComponent position,
            Entity building
    ) {

        PositionComponent origin = building
                .getComponent(PositionComponent.class)
                .orElse(null);

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElse(null);

        return origin != null
                && structure != null
                && position.x() >= origin.x()
                && position.x() < origin.x() + structure.width()
                && position.y() >= origin.y()
                && position.y() < origin.y() + structure.height();
    }

    private static int amount(
            InventoryComponent inventory,
            ResourceType resource
    ) {

        return inventory == null
                ? 0
                : inventory.getAmount(resource);
    }

    private static double personality(
            Entity human,
            PersonalityAttribute attribute
    ) {

        return human.getComponent(PersonalityComponent.class)
                .map(personality -> personality.get(attribute))
                .orElse(0.5);
    }
}
