package com.zsim.core.simulation;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.infrastructure.InfrastructureConfig;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.skills.SkillType;
import com.zsim.core.simulation.systems.InfrastructureSystem;
import com.zsim.core.simulation.systems.InfrastructureSystem.Service;
import com.zsim.core.simulation.systems.WaterSupplySystem;
import com.zsim.core.time.SimulationClock;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InfrastructureSystemTest {

    @Test
    void publishesEachFailureOnceOnItsConfiguredDay() {
        var world = new WorldState("Services", 1, new TileMap(10, 10, 10));
        var infrastructure = new InfrastructureSystem();
        var chronicle = new EventChronicle();
        long outbreak = 21_600;

        infrastructure.update(world, outbreak, outbreak + InfrastructureConfig.CELLULAR_FAILURE, chronicle);
        assertFalse(infrastructure.isOperating(Service.CELLULAR));
        assertTrue(infrastructure.isOperating(Service.ELECTRICITY));
        assertTrue(infrastructure.isOperating(Service.WATER));

        long waterFailure = outbreak + InfrastructureConfig.WATER_FAILURE;
        infrastructure.update(world, outbreak, waterFailure, chronicle);
        infrastructure.update(world, outbreak, waterFailure + 60, chronicle);
        assertFalse(infrastructure.isOperating(Service.ELECTRICITY));
        assertFalse(infrastructure.isOperating(Service.WATER));
        assertEquals(3, chronicle.getTotalEvents());
        assertEquals(waterFailure, chronicle.getEvents().getFirst().time());
    }

    @Test
    void wellsContinueSupplyingWaterAfterMunicipalFailure() {
        var world = new WorldState("Water", 1, new TileMap(10, 10, 10));
        addBuilding(world, 1, 10, new WaterSupplyComponent(true));
        addBuilding(world, 2, 40, new WaterSupplyComponent(false, true));
        var human = new Entity(3);
        human.addComponent(new HealthComponent());
        var needs = new NeedsComponent(0, 80, 0);
        human.addComponent(needs);
        human.addComponent(new PositionComponent(15, 15));
        world.addEntity(human);
        var system = new WaterSupplySystem();
        system.initialize(world);
        system.update(List.of(), true, 0);

        system.update(List.of(human), true, InfrastructureConfig.WATER_FAILURE);
        assertEquals(80, needs.getThirst());

        human.addComponent(new PositionComponent(45, 15));
        system.update(List.of(human), true, InfrastructureConfig.WATER_FAILURE + 60);
        assertEquals(45, needs.getThirst());
    }

    @Test
    void occupiedGeneratorUsesDieselAndNeedsPartsAndAMechanicAfterWear() {
        var world = new WorldState("Generator", 1, new TileMap(10, 10, 10));
        addBuilding(world, 1, 10, new WaterSupplyComponent(true));
        Entity building = world.getEntity(1).orElseThrow();
        var generator = new BuildingPowerComponent();
        var supplies = new InventoryComponent();
        supplies.add(ResourceType.DIESEL, 10);
        supplies.add(ResourceType.SPARE_PARTS, 1);
        building.addComponent(generator);
        building.addComponent(supplies);

        var system = new InfrastructureSystem();
        var chronicle = new EventChronicle();
        long failure = InfrastructureConfig.ELECTRICITY_FAILURE;
        system.update(world, 0, failure - 60, chronicle);
        assertTrue(system.isBuildingPowered(building));
        system.update(world, 0, failure, chronicle);
        assertFalse(system.isBuildingPowered(building));
        assertEquals(10, supplies.getAmount(ResourceType.DIESEL));

        var operator = new Entity(2);
        operator.addComponent(new HumanComponent("Test", "Operator", 30));
        operator.addComponent(new HealthComponent());
        operator.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        operator.addComponent(new PositionComponent(15, 15));
        world.addEntity(operator);
        long start = failure + 60;
        system.update(world, 0, start, chronicle);
        assertTrue(system.isBuildingPowered(building));
        assertEquals(9, supplies.getAmount(ResourceType.DIESEL));

        long time = start;
        for (int load = 0; load < InfrastructureConfig.GENERATOR_LOADS_BEFORE_SERVICE; load++) {
            time += InfrastructureConfig.GENERATOR_RUNTIME_PER_LOAD;
            system.update(world, 0, time, chronicle);
        }

        assertTrue(generator.needsService());
        assertFalse(system.isBuildingPowered(building));
        assertEquals(4, supplies.getAmount(ResourceType.DIESEL));
        assertEquals(1, supplies.getAmount(ResourceType.SPARE_PARTS));
        var skill = new SkillComponent();
        skill.setLevel(SkillType.MECHANICS, 60);
        operator.addComponent(skill);
        system.update(world, 0, time + 60, chronicle);

        assertTrue(system.isBuildingPowered(building));
        assertEquals(0, supplies.getAmount(ResourceType.SPARE_PARTS));
        assertEquals(3, supplies.getAmount(ResourceType.DIESEL));
        operator.addComponent(new PositionComponent(50, 50));
        system.update(world, 0, time + 120, chronicle);
        assertFalse(system.isBuildingPowered(building));
        operator.addComponent(new PositionComponent(15, 15));
        system.update(world, 0, time + 180, chronicle);
        assertTrue(system.isBuildingPowered(building));
        assertEquals(3, supplies.getAmount(ResourceType.DIESEL));
    }

    @Test
    void rainCollectedBeforeTheWaterFailureBecomesDrinkableOnlyAfterTreatment() {
        var world = new WorldState("Water catchment", 1, new TileMap(10, 10, 10));
        addBuilding(world, 1, 10, new WaterSupplyComponent(true));
        Entity building = world.getEntity(1).orElseThrow();
        var tank = new RainCatchmentComponent();
        var supplies = new InventoryComponent();
        building.addComponent(tank);
        building.addComponent(supplies);

        var resident = new Entity(2);
        resident.addComponent(new HumanComponent("Test", "Resident", 30));
        resident.addComponent(new HealthComponent());
        resident.addComponent(new NeedsComponent(0, 85, 0));
        resident.addComponent(new PositionComponent(15, 15));
        resident.addComponent(new ResidenceComponent(1));
        resident.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        world.addEntity(resident);

        var water = new WaterSupplySystem();
        water.initialize(world);
        for (int day = 0; day < 12; day++) {
            water.update(List.of(), true, day * SimulationClock.SECONDS_PER_DAY);
        }
        assertTrue(tank.getUntreatedWater() >= 8);
        assertEquals(0, supplies.getAmount(ResourceType.WATER));

        long failure = InfrastructureConfig.WATER_FAILURE;
        water.update(List.of(resident), true, failure);
        int volumeAtFailure = tank.getUntreatedWater();
        assertEquals(85, resident.getComponent(NeedsComponent.class).orElseThrow().getThirst());
        assertEquals(0, supplies.getAmount(ResourceType.WATER));

        supplies.add(ResourceType.DISINFECTANT, 2);
        water.update(List.of(resident), true, failure + 60);
        assertEquals(8, supplies.getAmount(ResourceType.WATER));
        assertEquals(1, supplies.getAmount(ResourceType.DISINFECTANT));
        assertEquals(volumeAtFailure - 8, tank.getUntreatedWater());
        water.update(List.of(resident), true, failure + 120);
        assertEquals(8, supplies.getAmount(ResourceType.WATER));
        assertEquals(1, supplies.getAmount(ResourceType.DISINFECTANT));
    }

    private void addBuilding(WorldState world, long id, double x, WaterSupplyComponent supply) {
        var building = new Entity(id);
        building.addComponent(new BuildingComponent("house", "House", 10, 10));
        building.addComponent(new PositionComponent(x, 10));
        building.addComponent(new StructuralIntegrityComponent(100));
        building.addComponent(supply);
        world.addEntity(building);
    }
}
