package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.survival.SupplyAssessment;
import com.zsim.core.time.SimulationClock;
import com.zsim.core.infrastructure.InfrastructureConfig;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.world.WorldState;

import java.util.List;

public final class WaterSupplySystem {

    private static final WaterSupplyComponent DEFAULT_SUPPLY = new WaterSupplyComponent(true);
    private final BuildingVisibility visibility = new BuildingVisibility();
    private WorldState world;
    private long outbreakStart = -1;
    private long lastWeatherDay = -1;
    private List<RainCatchmentComponent> catchments = List.of();
    private final EventChronicle chronicle;

    public WaterSupplySystem() {
        this(null);
    }

    public WaterSupplySystem(EventChronicle chronicle) {
        this.chronicle = chronicle;
    }

    public void initialize(WorldState world) {
        this.world = world;
        outbreakStart = -1;
        lastWeatherDay = -1;
        catchments = world.getEntities().stream()
                .flatMap(entity -> entity.getComponent(RainCatchmentComponent.class).stream()).toList();
        visibility.initialize(world);
    }

    public boolean isAvailable(long time) {
        return outbreakStart < 0 || time - outbreakStart < InfrastructureConfig.WATER_FAILURE;
    }

    public void update(List<Entity> humans, boolean outbreakStarted, long time) {
        if (outbreakStarted && outbreakStart < 0) {
            outbreakStart = time;
        }

        boolean municipal = isAvailable(time);
        updateRainCatchments(time, municipal);
        boolean considerTreatment = !municipal && !catchments.isEmpty();
        for (Entity human : humans) {
            if (!human.getComponent(HealthComponent.class).map(HealthComponent::isAlive).orElse(false)) {
                continue;
            }

            NeedsComponent needs = human.getComponent(NeedsComponent.class).orElse(null);
            PositionComponent position = human.getComponent(PositionComponent.class).orElse(null);
            if (needs == null || position == null || (needs.getThirst() < 45
                    && (!considerTreatment || !human.hasComponent(OutbreakAwarenessComponent.class)))) {
                continue;
            }

            long buildingId = visibility.buildingAt(position.x(), position.y());
            Entity building = world.getEntity(buildingId).orElse(null);
            if (building == null || !building.getComponent(StructuralIntegrityComponent.class)
                    .map(integrity -> integrity.getIntegrity() >= 40).orElse(false)) {
                continue;
            }

            WaterSupplyComponent supply = building.getComponent(WaterSupplyComponent.class).orElse(DEFAULT_SUPPLY);
            if (supply.well() || municipal && supply.municipalConnection()) {
                if (needs.getThirst() >= 45) {
                    needs.satisfyThirst(35);
                }
            } else if (considerTreatment) {
                treatShelterWater(human, building, time);
            }
        }
    }

    private void updateRainCatchments(long time, boolean municipal) {
        if (catchments.isEmpty()) {
            return;
        }
        long day = time / SimulationClock.SECONDS_PER_DAY;
        if (day != lastWeatherDay) {
            var weather = new SeedManager(world.getSeed()).createRandom("weather/rain/" + day);
            int rainfall = weather.nextDouble() < 0.38 ? 10 + weather.nextInt(23) : 0;
            if (rainfall > 0) {
                catchments.forEach(tank -> tank.collect(rainfall));
            }
            lastWeatherDay = day;
        }
        catchments.forEach(tank -> tank.setTreatmentEnabled(!municipal));
    }

    private void treatShelterWater(Entity human, Entity building, long time) {
        RainCatchmentComponent tank = building.getComponent(RainCatchmentComponent.class).orElse(null);
        InventoryComponent storage = building.getComponent(InventoryComponent.class).orElse(null);
        if (tank == null || !tank.hasWaterToTreat() || storage == null
                || storage.has(ResourceType.WATER, SupplyAssessment.shelterDailyWater(building))
                || !human.hasComponent(OutbreakAwarenessComponent.class)
                || human.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(0) < 13
                || SupplyAssessment.shelter(world, human) != building
                || human.getComponent(ThreatComponent.class).map(ThreatComponent::isFleeing).orElse(false)) {
            return;
        }

        int amount = tank.treat(time, storage, human.getComponent(InventoryComponent.class).orElse(null));
        if (amount > 0 && chronicle != null) {
            chronicle.publish(world, time, EventCategory.SURVIVAL, EventImportance.NORMAL,
                    "Agent #" + human.getId() + " treated " + amount + " units of rainwater at shelter #"
                            + building.getId() + ".", human.getId());
        }
    }
}
