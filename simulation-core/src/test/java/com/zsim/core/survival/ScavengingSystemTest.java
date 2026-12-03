package com.zsim.core.survival;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.simulation.systems.ScavengingSystem;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScavengingSystemTest {

    private WorldState world;
    private Entity human;
    private Entity supermarket;

    private final ScavengingSystem system =
            new ScavengingSystem();

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Scavenging Test",
                12345L,
                new TileMap(100, 100, 10)
        );

        supermarket = new Entity(1);

        supermarket.addComponent(
                new BuildingComponent(
                        "supermarket_medium",
                        "Supermarket",
                        40,
                        30
                )
        );

        supermarket.addComponent(
                new PositionComponent(200, 200)
        );

        supermarket.addComponent(
                new StructuralIntegrityComponent(100)
        );

        supermarket.addComponent(
                new InventoryComponent()
        );

        stock().add(ResourceType.WATER, 100);
        stock().add(ResourceType.FOOD, 100);

        world.addEntity(supermarket);

        human = new Entity(100);

        human.addComponent(
                new HumanComponent(
                        "Test", "Human", 35
                )
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(100, 200)
        );

        human.addComponent(
                new MovementComponent(1.3, 12345L)
        );

        human.addComponent(new NavigationComponent());
        human.addComponent(new ActivityComponent());
        human.addComponent(new InventoryComponent());

        human.addComponent(
                new NeedsComponent(0, 80, 0)
        );

        human.addComponent(
                new OutbreakAwarenessComponent(
                        0, "Test"
                )
        );

        world.addEntity(human);
    }

    @Test
    void woundedSurvivorGetsABandageFromAKnownPharmacy() {
        human.addComponent(new NeedsComponent(0, 0, 0));
        personal().add(ResourceType.FOOD, 10);
        personal().add(ResourceType.WATER, 12);
        human.getComponent(HealthComponent.class).orElseThrow()
                .applyWound(HealthComponent.WoundType.TRAUMA, 0, 900, 12);

        Entity pharmacy = new Entity(2);
        pharmacy.addComponent(new BuildingComponent("pharmacy", "Pharmacy", 10, 10));
        pharmacy.addComponent(new PositionComponent(120, 200));
        pharmacy.addComponent(new StructuralIntegrityComponent(100));
        InventoryComponent medicalStock = new InventoryComponent();
        medicalStock.add(ResourceType.BANDAGES, 3);
        pharmacy.addComponent(medicalStock);
        world.addEntity(pharmacy);

        assertTrue(system.update(world, human, 0));
        assertEquals(2L, task().getTargetBuildingId());
        assertEquals(ResourceType.BANDAGES, task().getResource());

        human.addComponent(new PositionComponent(125, 205));
        system.update(world, human, 60);
        system.update(world, human, 180);

        assertEquals(1, personal().getAmount(ResourceType.BANDAGES));
        assertEquals(2, medicalStock.getAmount(ResourceType.BANDAGES));
        assertFalse(human.getComponent(SupplyDeliveryComponent.class).orElseThrow().hasDelivery());
    }

    @Test
    void thirstyHumanSearchesForWater() {

        assertTrue(
                system.update(world, human, 0)
        );

        ScavengingComponent task = task();

        assertTrue(task.isActive());

        assertEquals(
                ResourceType.WATER,
                task.getResource()
        );

        assertEquals(
                Long.valueOf(1),
                task.getTargetBuildingId()
        );
    }

    @Test
    void resourcesCannotBeCollectedRemotely() {

        system.update(world, human, 0);
        system.update(world, human, 600);

        assertEquals(
                0,
                personal().getAmount(ResourceType.WATER)
        );

        assertEquals(
                100,
                stock().getAmount(ResourceType.WATER)
        );
    }

    @Test
    void arrivingStartsBuildingSearch() {

        system.update(world, human, 0);

        arrive();

        system.update(world, human, 60);

        assertEquals(
                ActivityType.SCAVENGING,
                human.getComponent(ActivityComponent.class)
                        .orElseThrow()
                        .getCurrentActivity()
        );

        assertEquals(
                0,
                personal().getAmount(ResourceType.WATER)
        );
    }

    @Test
    void collectionStopsAtCarryingCapacityAndLeavesTheRestInStorage() {

        int remaining = CarryingCapacity.maximumGrams(human) - 2_000;
        personal().add(ResourceType.AMMUNITION, remaining / CarryingCapacity.gramsPerUnit(ResourceType.AMMUNITION));

        assertTrue(system.update(world, human, 0));
        arrive();
        system.update(world, human, 60);
        system.update(world, human, 180);

        assertEquals(2, personal().getAmount(ResourceType.WATER));
        assertEquals(98, stock().getAmount(ResourceType.WATER));
        assertEquals(0, CarryingCapacity.unitsThatFit(human, personal(), ResourceType.WATER));
    }

    @Test
    void completedSearchTransfersActualWater() {

        system.update(world, human, 0);

        arrive();

        system.update(world, human, 60);
        system.update(world, human, 180);

        assertEquals(
                16,
                personal().getAmount(ResourceType.WATER)
        );

        assertEquals(
                84,
                stock().getAmount(ResourceType.WATER)
        );

        assertEquals(
                1,
                task().getSuccessfulSearches()
        );

        assertFalse(task().isActive());
    }

    @Test
    void searchCannotCreateMissingResources() {

        stock().clear();

        system.update(world, human, 0);

        arrive();

        system.update(world, human, 60);
        system.update(world, human, 180);

        assertEquals(
                0,
                personal().getAmount(ResourceType.WATER)
        );

        assertEquals(
                1,
                task().getFailedSearches()
        );

        assertFalse(task().isActive());
    }

    @Test
    void depletedBuildingIsRemembered() {

        stock().clear();

        system.update(world, human, 0);

        arrive();

        system.update(world, human, 60);
        system.update(world, human, 180);

        BuildingKnowledgeComponent knowledge = human
                .getComponent(BuildingKnowledgeComponent.class)
                .orElseThrow();

        assertFalse(
                knowledge.canSearch(
                        1,
                        ResourceType.WATER,
                        300
                )
        );

        assertTrue(
                knowledge.canSearch(
                        1,
                        ResourceType.FOOD,
                        300
                )
        );
    }

    @Test
    void unknownInventoryDoesNotInfluenceDestination() {

        stock().clear();

        // The survivor should still try the supermarket,
        // because its inventory has not been observed.
        assertTrue(
                system.update(world, human, 0)
        );

        assertEquals(
                Long.valueOf(1),
                task().getTargetBuildingId()
        );
    }

    @Test
    void rememberedSuppliesGuideTheTripWithoutReadingRemoteInventory() {
        var knowledge = new BuildingKnowledgeComponent();
        knowledge.observeSupply(supermarket.getId(), ResourceType.WATER, 0, 0);
        human.addComponent(knowledge);
        var warehouse = new Entity(3);
        warehouse.addComponent(new BuildingComponent("warehouse", "Warehouse", 20, 20));
        warehouse.addComponent(new PositionComponent(300, 190));
        warehouse.addComponent(new InventoryComponent());
        world.addEntity(warehouse);
        knowledge.hearSupplyTip(new BuildingKnowledgeComponent.SupplySighting(
                warehouse.getId(), ResourceType.WATER, 10, 0, true), 60);

        assertEquals(100, stock().getAmount(ResourceType.WATER));
        assertTrue(system.update(world, human, 60));
        assertEquals(warehouse.getId(), task().getTargetBuildingId());
        assertEquals(ResourceType.WATER, task().getResource());
    }

    @Test
    void sufficientPersonalSuppliesPreventSearch() {

        var targets = SupplyAssessment.assess(world, human);
        personal().add(ResourceType.FOOD, targets.desiredFood());
        personal().add(ResourceType.WATER, targets.desiredWater());

        assertFalse(
                system.update(world, human, 0)
        );

        assertFalse(task().isActive());
    }

    @Test
    void rememberedDangerPreventsScavengingTrip() {

        ThreatComponent threat =
                new ThreatComponent();

        threat.rememberDanger(220, 215, 0);

        human.addComponent(threat);

        assertFalse(
                system.update(world, human, 0)
        );

        assertFalse(task().isActive());
    }

    @Test
    void fleeingInterruptsScavenging() {

        system.update(world, human, 0);

        ThreatComponent threat =
                new ThreatComponent();

        threat.observe(999, 110, 200, 60);

        human.addComponent(threat);

        human.getComponent(MovementComponent.class)
                .orElseThrow()
                .setDestination(50, 200);

        system.update(world, human, 60);

        assertFalse(task().isActive());

        assertEquals(
                50,
                human.getComponent(MovementComponent.class)
                        .orElseThrow()
                        .getDestinationX(),
                0.001
        );
    }

    @Test
    void generatorShortageSendsAProvisionedSurvivorToCollectDiesel() {
        var home = new Entity(2);
        home.addComponent(new BuildingComponent("house", "Generator shelter", 20, 20));
        home.addComponent(new PositionComponent(90, 190));
        var homeStock = new InventoryComponent();
        home.addComponent(homeStock);
        var generator = new BuildingPowerComponent();
        home.addComponent(generator);
        world.addEntity(home);
        human.addComponent(new ResidenceComponent(home.getId()));
        human.addComponent(new NeedsComponent(0, 0, 0));
        personal().add(ResourceType.FOOD, 10);
        personal().add(ResourceType.WATER, 12);
        generator.update(0, true, false, homeStock);

        var pump = new Entity(3);
        pump.addComponent(new BuildingComponent("gas_station", "Gas station", 20, 20));
        pump.addComponent(new PositionComponent(240, 190));
        world.addEntity(pump);

        assertTrue(system.update(world, human, 0));
        assertEquals(ResourceType.DIESEL, task().getResource());
        assertEquals(pump.getId(), task().getTargetBuildingId());
    }

    @Test
    void farmForecastPromptsAFoodTripWhileOrdinaryStocksStillLookAdequate() {
        var home = new Entity(2);
        home.addComponent(new BuildingComponent("farm", "Working farm", 20, 20));
        home.addComponent(new PositionComponent(90, 190));
        var homeStock = new InventoryComponent();
        homeStock.add(ResourceType.FOOD, 16);
        homeStock.add(ResourceType.WATER, 45);
        homeStock.add(ResourceType.SEEDS, 2);
        home.addComponent(homeStock);
        var occupancy = new BuildingOccupancyComponent(8, 8);
        occupancy.addResident(human.getId());
        for (long id = 200; id < 207; id++) {
            occupancy.addResident(id);
        }
        home.addComponent(occupancy);
        var farm = new FarmComponent();
        home.addComponent(farm);
        world.addEntity(home);
        human.addComponent(new ResidenceComponent(home.getId()));
        human.addComponent(new NeedsComponent(0, 0, 0));
        var personality = new PersonalityComponent();
        personality.set(PersonalityAttribute.CAUTIOUSNESS, 0);
        personality.set(PersonalityAttribute.DISCIPLINE, 0);
        personality.set(PersonalityAttribute.SELFISHNESS, 0);
        human.addComponent(personality);
        assertTrue(farm.plant(homeStock, 0, 50));

        var supplies = SupplyAssessment.assess(world, human);
        var forecast = Farming.forecastAtHome(world, human, 0, supplies);
        assertEquals(0, supplies.foodDeficit());
        assertEquals(18, forecast.projectedFood());
        assertEquals(6, forecast.shortfall());
        assertTrue(system.update(world, human, 0));
        assertEquals(ResourceType.FOOD, task().getResource());
        assertEquals(16, homeStock.getAmount(ResourceType.FOOD));
    }

    @Test
    void aShelterWithCollectedRainChoosesToFindTreatmentSupplies() {
        var home = new Entity(2);
        home.addComponent(new BuildingComponent("house", "Rainwater shelter", 20, 20));
        home.addComponent(new PositionComponent(90, 190));
        home.addComponent(new InventoryComponent());
        var tank = new RainCatchmentComponent();
        tank.collect(16);
        tank.setTreatmentEnabled(true);
        home.addComponent(tank);
        world.addEntity(home);
        human.addComponent(new ResidenceComponent(home.getId()));
        human.addComponent(new NeedsComponent(0, 0, 0));
        personal().add(ResourceType.FOOD, 10);

        var pharmacy = new Entity(3);
        pharmacy.addComponent(new BuildingComponent("pharmacy", "Pharmacy", 20, 20));
        pharmacy.addComponent(new PositionComponent(240, 190));
        world.addEntity(pharmacy);

        assertTrue(system.update(world, human, 0));
        assertEquals(ResourceType.DISINFECTANT, task().getResource());
        assertEquals(pharmacy.getId(), task().getTargetBuildingId());
    }

    private void arrive() {

        human.addComponent(
                new PositionComponent(220, 215)
        );
    }

    private InventoryComponent personal() {

        return human.getComponent(
                InventoryComponent.class
        ).orElseThrow();
    }

    private InventoryComponent stock() {

        return supermarket.getComponent(
                InventoryComponent.class
        ).orElseThrow();
    }

    private ScavengingComponent task() {

        return human.getComponent(
                ScavengingComponent.class
        ).orElseThrow();
    }
}
