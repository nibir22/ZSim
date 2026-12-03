package com.zsim.core.simulation;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.occupation.OccupationType;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.skills.SkillType;
import com.zsim.core.social.RelationshipType;
import com.zsim.core.simulation.systems.InfectionSystem;
import com.zsim.core.simulation.systems.MovementSystem;
import com.zsim.core.simulation.systems.RoadTransportSystem;
import com.zsim.core.simulation.systems.ZombieBehaviorSystem;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.zombie.ZombieState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoadTransportTest {

    private WorldState world;
    private TileMap map;
    private Entity driver;
    private Entity vehicle;
    private MovementComponent movement;
    private ZombieBehaviorSystem zombies;

    @BeforeEach
    void setup() {
        map = new TileMap(50, 5, 10);
        for (int y = 0; y < 5; y++) {
            map.setTerrain(15, y, TerrainType.WATER);
        }
        for (int x = 0; x < 50; x++) {
            map.setTerrain(x, 2, TerrainType.ROAD);
        }
        world = new WorldState("Highway", 1, map);
        vehicle = new Entity(1);
        vehicle.addComponent(new PositionComponent(25, 25));
        world.addEntity(vehicle);

        driver = new Entity(2);
        driver.addComponent(new HumanComponent("Test", "Driver", 25));
        driver.addComponent(new HealthComponent());
        driver.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        driver.addComponent(new PositionComponent(25, 25));
        driver.addComponent(new NavigationComponent());
        movement = new MovementComponent(1.3, 1);
        movement.setDestination(455, 26);
        driver.addComponent(movement);
        world.addEntity(driver);
        zombies = new ZombieBehaviorSystem();
    }

    @Test
    void survivorUsesBridgeAndKeepsWalkingDestinationAfterParking() {
        var car = new RoadVehicle(800);
        vehicle.addComponent(car);
        var system = new RoadTransportSystem(world, new EventChronicle());

        system.update(List.of(driver), zombies, 5);
        assertEquals(2L, car.getDriverId());
        assertTrue(driver.hasComponent(DrivingComponent.class));

        for (long time = 6; time <= 45; time++) {
            system.update(List.of(driver), zombies, time);
            PositionComponent location = vehicle.getComponent(PositionComponent.class).orElseThrow();
            assertEquals(25, location.y(), 0.00001);
        }

        assertNull(car.getDriverId());
        assertFalse(driver.hasComponent(DrivingComponent.class));
        assertEquals(455, driver.getComponent(PositionComponent.class).orElseThrow().x(), 0.00001);
        assertEquals(370, car.getRemainingRange(), 0.00001);
        assertTrue(movement.hasDestination());
        assertEquals(26, movement.getDestinationY());
    }

    @Test
    void quietFactionParksOutsideItsShelterAndFinishesTheTripOnFoot() {
        var car = new RoadVehicle(800);
        vehicle.addComponent(car);
        var shelter = new Entity(10);
        shelter.addComponent(new BuildingComponent("house", "Safehouse", 20, 10));
        shelter.addComponent(new PositionComponent(420, 10));
        world.addEntity(shelter);
        var group = new FactionComponent(1, shelter.getId(), 0, driver.getId(),
                FactionComponent.AdmissionRule.CLOSE_TIES);
        group.addMember(driver.getId());
        driver.addComponent(group);
        var system = new RoadTransportSystem(world, new EventChronicle());

        system.update(List.of(driver), zombies, 5);
        assertTrue(driver.hasComponent(DrivingComponent.class));
        for (long time = 6; time <= 45; time++) {
            system.update(List.of(driver), zombies, time);
        }

        assertFalse(driver.hasComponent(DrivingComponent.class));
        assertNull(car.getDriverId());
        double parkedAt = vehicle.getComponent(PositionComponent.class).orElseThrow().x();
        assertTrue(parkedAt > 350 && parkedAt <= 385);
        assertEquals(455, movement.getDestinationX());
        assertTrue(movement.hasDestination());
    }

    @Test
    void aMechanicCanRestoreABrokenVehicleUsingRealSupplies() {
        var car = new RoadVehicle(800, 14);
        vehicle.addComponent(car);
        var supplies = new InventoryComponent();
        supplies.add(ResourceType.SPARE_PARTS, 2);
        supplies.add(ResourceType.TOOLS, 1);
        driver.addComponent(supplies);
        var chronicle = new EventChronicle();
        var system = new RoadTransportSystem(world, chronicle);

        system.update(List.of(driver), zombies, 5);
        assertNull(car.getDriverId());
        assertEquals(2, supplies.getAmount(ResourceType.SPARE_PARTS));

        var skills = new SkillComponent();
        skills.setLevel(SkillType.MECHANICS, 60);
        driver.addComponent(skills);
        system.update(List.of(driver), zombies, 10);
        assertTrue(driver.hasComponent(DrivingComponent.class));
        assertEquals(driver.getId(), car.getDriverId());
        assertFalse(car.needsRepair());
        assertEquals(1, supplies.getAmount(ResourceType.SPARE_PARTS));
        assertEquals(1, supplies.getAmount(ResourceType.TOOLS));
        assertEquals(1, chronicle.getEvents().stream()
                .filter(event -> event.description().contains("restored a broken-down vehicle")).count());
    }

    @Test
    void aBreakdownEndsDrivingAndPreservesTheSurvivorsDestination() {
        var car = new RoadVehicle(800, 20.25);
        vehicle.addComponent(car);
        var chronicle = new EventChronicle();
        var system = new RoadTransportSystem(world, chronicle);
        system.update(List.of(driver), zombies, 5);
        assertTrue(driver.hasComponent(DrivingComponent.class));

        for (long time = 6; time <= 45; time++) {
            system.update(List.of(driver), zombies, time);
        }

        assertTrue(car.needsRepair());
        assertFalse(driver.hasComponent(DrivingComponent.class));
        assertNull(car.getDriverId());
        assertEquals(700, car.getRemainingRange(), 0.00001);
        assertEquals(125, driver.getComponent(PositionComponent.class).orElseThrow().x(), 0.00001);
        assertEquals(455, movement.getDestinationX());
        assertEquals(1, chronicle.getEvents().stream()
                .filter(event -> event.description().contains("continued on foot after a vehicle broke down")).count());
    }

    @Test
    void aChildWithTheSameDestinationCanRideWithAParentAndContinueOnFoot() {
        vehicle.addComponent(new RoadVehicle(800));
        var child = new Entity(3);
        child.addComponent(new HumanComponent("Test", "Child", 10));
        child.addComponent(new HealthComponent());
        child.addComponent(new PositionComponent(27, 25));
        child.addComponent(new NavigationComponent());
        var walkingOrder = new MovementComponent(1.0, child.getId());
        walkingOrder.setDestination(455, 26);
        child.addComponent(walkingOrder);
        world.addEntity(child);
        var family = new RelationshipComponent();
        family.addRelationship(child.getId(), RelationshipType.CHILD, 1);
        driver.addComponent(family);

        var system = new RoadTransportSystem(world, new EventChronicle());
        var travellers = List.of(driver, child);
        system.update(travellers, zombies, 5);
        assertEquals(vehicle.getId(), child.getComponent(RoadPassenger.class).orElseThrow().vehicleId());

        var pedestrianSystem = new MovementSystem();
        for (long time = 6; time <= 45; time++) {
            system.update(travellers, zombies, time);
            if (child.hasComponent(RoadPassenger.class)) {
                pedestrianSystem.update(world, travellers, 1, time);
                assertEquals(driver.getComponent(PositionComponent.class), child.getComponent(PositionComponent.class));
            }
        }

        assertFalse(child.hasComponent(RoadPassenger.class));
        assertEquals(455, child.getComponent(PositionComponent.class).orElseThrow().x());
        assertTrue(walkingOrder.hasDestination());
        assertEquals(26, walkingOrder.getDestinationY());
    }

    @Test
    void fuelRunsOutAndEngineNoiseAttractsZombies() {
        var car = new RoadVehicle(61);
        vehicle.addComponent(car);
        var system = new RoadTransportSystem(world, new EventChronicle());
        for (long time = 5; time <= 11; time++) {
            system.update(List.of(driver), zombies, time);
        }

        assertEquals(0, car.getRemainingRange());
        assertNull(car.getDriverId());
        assertEquals(86, driver.getComponent(PositionComponent.class).orElseThrow().x(), 0.00001);
        assertTrue(movement.hasDestination());

        Entity walker = new Entity(3);
        walker.addComponent(new PositionComponent(25, 15));
        walker.addComponent(new MovementComponent(1, 2));
        walker.addComponent(new NavigationComponent());
        var zombie = new ZombieComponent(0);
        walker.addComponent(zombie);
        world.addEntity(walker);
        zombies.update(world, List.of(walker), new InfectionSystem(), 11);
        assertEquals(ZombieState.INVESTIGATING, zombie.getState());
    }

    @Test
    void strandedCarUsesSupplyAtNearbyGasStation() {
        var car = new RoadVehicle(0);
        vehicle.addComponent(car);
        var station = new Entity(4);
        station.addComponent(new PositionComponent(25, 45));
        station.addComponent(new BuildingComponent("gas_station", "Gas station", 15, 15));
        station.addComponent(new StructuralIntegrityComponent(100));
        var gasoline = new InventoryComponent();
        gasoline.add(ResourceType.GASOLINE, 2);
        station.addComponent(gasoline);
        world.addEntity(station);
        var system = new RoadTransportSystem(world, new EventChronicle());

        system.update(List.of(driver), zombies, 5);
        assertEquals(1, gasoline.getAmount(ResourceType.GASOLINE));
        assertEquals(1_500, car.getRemainingRange());
        assertTrue(driver.hasComponent(DrivingComponent.class));
    }

    @Test
    void survivorCanWalkToAParkedCarBeforeContinuingTrip() {
        vehicle.addComponent(new RoadVehicle(800));
        driver.addComponent(new PositionComponent(25, 45));
        var system = new RoadTransportSystem(world, new EventChronicle());

        system.update(List.of(driver), zombies, 5);
        assertFalse(driver.hasComponent(DrivingComponent.class));
        assertEquals(25, movement.getDestinationX());
        assertEquals(25, movement.getDestinationY());

        var walking = new MovementSystem();
        for (long time = 6; time <= 35 && !driver.hasComponent(DrivingComponent.class); time++) {
            system.update(List.of(driver), zombies, time);
            walking.update(world, List.of(driver), 1, time);
        }
        assertTrue(driver.hasComponent(DrivingComponent.class));
        assertEquals(455, movement.getDestinationX());
        assertEquals(26, movement.getDestinationY());
    }

    @Test
    void passingCarsQueueBehindOccupiedRoadTiles() {
        vehicle.addComponent(new RoadVehicle(800));

        Entity frontCar = new Entity(4);
        frontCar.addComponent(new PositionComponent(35, 25));
        frontCar.addComponent(new RoadVehicle(800));
        world.addEntity(frontCar);

        Entity frontDriver = new Entity(5);
        frontDriver.addComponent(new HumanComponent("Test", "Front driver", 25));
        frontDriver.addComponent(new HealthComponent());
        frontDriver.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        frontDriver.addComponent(new PositionComponent(35, 25));
        frontDriver.addComponent(new NavigationComponent());
        var frontMovement = new MovementComponent(1.3, 5);
        frontMovement.setDestination(455, 26);
        frontDriver.addComponent(frontMovement);
        world.addEntity(frontDriver);

        var system = new RoadTransportSystem(world, new EventChronicle());
        var people = List.of(driver, frontDriver);
        system.update(people, zombies, 5);
        assertTrue(driver.hasComponent(DrivingComponent.class));
        assertTrue(frontDriver.hasComponent(DrivingComponent.class));

        system.update(people, zombies, 6);
        assertEquals(25, vehicle.getComponent(PositionComponent.class).orElseThrow().x());
        assertTrue(driver.hasComponent(DrivingComponent.class));

        system.update(people, zombies, 7);
        assertTrue(vehicle.getComponent(PositionComponent.class).orElseThrow().x() > 25);
    }

    @Test
    void commuterCanUseAnAssignedCarBeforeTheOutbreak() {
        vehicle.addComponent(new RoadVehicle(800));
        driver.removeComponent(OutbreakAwarenessComponent.class);
        Entity job = new Entity(4);
        job.addComponent(new PositionComponent(455, 26));
        world.addEntity(job);
        driver.addComponent(new OccupationComponent(OccupationType.SERVICE_WORKER, job.getId()));

        var system = new RoadTransportSystem(world, new EventChronicle());
        system.update(List.of(driver), zombies, 5);
        assertTrue(driver.hasComponent(DrivingComponent.class));
    }

    @Test
    void bridgeClosurePreventsVehicleRoute() {
        vehicle.addComponent(new RoadVehicle(1000));
        map.setTerrain(15, 2, TerrainType.WATER);
        var system = new RoadTransportSystem(world, new EventChronicle());
        system.update(List.of(driver), zombies, 5);
        assertFalse(driver.hasComponent(DrivingComponent.class));
        assertTrue(movement.hasDestination());
    }
}
