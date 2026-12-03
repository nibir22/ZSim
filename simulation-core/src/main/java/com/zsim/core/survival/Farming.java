package com.zsim.core.survival;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.skills.SkillType;
import com.zsim.core.time.SimulationClock;
import com.zsim.core.world.WorldState;

public final class Farming {

    public enum Task {
        PLANT,
        HARVEST
    }

    public record Work(Entity farm, Task task, double agriculture) {
    }

    public record Forecast(double daysUntilHarvest, int projectedFood, int foodNeeded, int storedFood) {
        public int shortfall() {
            return Math.max(0, foodNeeded - storedFood);
        }

        public double shortagePressure() {
            return shortfall() / (double) Math.max(1, foodNeeded);
        }
    }

    private Farming() {
    }

    public static Forecast forecastAtHome(WorldState world, Entity human, long time, SupplyAssessment.Assessment supplies) {
        Entity shelter = SupplyAssessment.shelter(world, human);
        PositionComponent position = human.getComponent(PositionComponent.class).orElse(null);
        return shelter == null || position == null || !SupplyAssessment.inside(position, shelter)
                ? null : forecast(shelter, time, supplies.occupants(), supplies.storedFood() + supplies.personalFood());
    }

    public static Forecast forecast(Entity shelter, long time, int occupants, int storedFood) {
        FarmComponent farm = shelter.getComponent(FarmComponent.class).orElse(null);
        if (farm == null || !farm.hasCrop()) {
            return null;
        }
        double days = Math.max(0, farm.getReadyAt() - time) / (double) SimulationClock.SECONDS_PER_DAY;
        int foodNeeded = (int) Math.ceil(days * Math.max(1, occupants) * SupplyAssessment.FOOD_PER_DAY);
        return new Forecast(days, farm.getProjectedFood(), foodNeeded, storedFood);
    }

    public static Work select(WorldState world, Entity human, long time, double foodDays) {
        Entity shelter = SupplyAssessment.shelter(world, human);
        var position = human.getComponent(PositionComponent.class).orElse(null);
        if (shelter == null || position == null || !SupplyAssessment.inside(position, shelter)) {
            return null;
        }

        FarmComponent farm = shelter.getComponent(FarmComponent.class).orElse(null);
        if (farm == null) {
            return null;
        }

        InventoryComponent stock = shelter.getComponent(InventoryComponent.class).orElse(null);
        double agriculture = human.getComponent(SkillComponent.class)
                .map(skills -> skills.getLevel(SkillType.AGRICULTURE)).orElse(0.0);

        if (stock == null) {
            return null;
        }

        if (farm.isReady(time)) {
            return new Work(shelter, Task.HARVEST, agriculture);
        }

        double daysToHarvest = FarmComponent.GROWTH_SECONDS / (double) SimulationClock.SECONDS_PER_DAY;
        if (!farm.hasCrop() && agriculture >= 20 && foodDays < daysToHarvest + 2
                && stock.has(ResourceType.SEEDS, FarmComponent.SEEDS_PER_CROP)) {
            return new Work(shelter, Task.PLANT, agriculture);
        }

        return null;
    }
}
