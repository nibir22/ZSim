package com.zsim.core.residence;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResidenceSystemTest {

    private WorldState world;
    private ResidenceSystem system;

    private Entity firstHouse;
    private Entity secondHouse;
    private Entity warehouse;
    private Entity human;

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Residence Test",
                12345L,
                new TileMap(10, 10, 10)
        );

        firstHouse = createBuilding(1, 4, 8);
        secondHouse = createBuilding(2, 4, 8);
        warehouse = createBuilding(3, 0, 20);

        human = new Entity(100);

        human.addComponent(
                new HumanComponent(
                        "James", "Miller", 35
                )
        );

        human.addComponent(
                new ResidenceComponent(1)
        );

        human.addComponent(
                new PositionComponent(10, 10)
        );

        world.addEntity(human);

        system = new ResidenceSystem(world);
        system.initializeResidents();
    }

    @Test
    void initialResidenceIsRegistered() {

        assertTrue(
                occupancy(firstHouse).hasResident(100)
        );

        assertEquals(
                1,
                occupancy(firstHouse).getResidentCount()
        );
    }

    @Test
    void relocationUpdatesBothBuildings() {

        assertEquals(
                ResidenceSystem.Result.SUCCESS,
                system.relocate(
                        100, 2, 86400, "Relocated"
                )
        );

        assertFalse(
                occupancy(firstHouse).hasResident(100)
        );

        assertTrue(
                occupancy(secondHouse).hasResident(100)
        );

        assertEquals(
                2,
                residence().getCurrentBuildingId()
                        .orElseThrow()
        );
    }

    @Test
    void originalResidenceIsPreserved() {

        system.relocate(
                100, 2, 86400, "Relocated"
        );

        assertEquals(
                1,
                residence().getOriginalBuildingId()
        );
    }

    @Test
    void relocationDoesNotTeleportAgent() {

        PositionComponent before = human
                .getComponent(PositionComponent.class)
                .orElseThrow();

        system.relocate(
                100, 2, 86400, "Relocated"
        );

        assertEquals(
                before,
                human.getComponent(PositionComponent.class)
                        .orElseThrow()
        );
    }

    @Test
    void fullBuildingRejectsRelocation() {

        for (int i = 0; i < 4; i++) {
            occupancy(secondHouse).addResident(200 + i);
        }

        assertEquals(
                ResidenceSystem.Result.NO_AVAILABLE_SPACE,
                system.relocate(
                        100, 2, 86400, "Relocated"
                )
        );

        assertTrue(
                occupancy(firstHouse).hasResident(100)
        );

        assertEquals(1, residence().buildingId());
    }

    @Test
    void destroyedBuildingRejectsRelocation() {

        secondHouse.getComponent(
                StructuralIntegrityComponent.class
        ).orElseThrow().damage(100);

        assertEquals(
                ResidenceSystem.Result.BUILDING_UNSAFE,
                system.relocate(
                        100, 2, 86400, "Relocated"
                )
        );

        assertEquals(1, residence().buildingId());
    }

    @Test
    void nonResidentialBuildingCanProvideShelter() {

        assertEquals(
                ResidenceSystem.Result.SUCCESS,
                system.assignTemporaryShelter(100, 3)
        );

        assertTrue(
                occupancy(warehouse)
                        .hasTemporaryOccupant(100)
        );

        assertEquals(
                3,
                residence().getTemporaryShelterId()
                        .orElseThrow()
        );

        assertEquals(1, residence().buildingId());
    }

    @Test
    void nonResidentialBuildingRejectsPermanentResidence() {

        assertEquals(
                ResidenceSystem.Result.NO_AVAILABLE_SPACE,
                system.relocate(
                        100, 3, 86400, "Relocated"
                )
        );
    }

    @Test
    void abandoningResidenceAllowsHomelessness() {

        system.abandonResidence(
                100, 86400, "Home destroyed"
        );

        assertFalse(residence().hasResidence());

        assertFalse(
                occupancy(firstHouse).hasResident(100)
        );

        assertEquals(
                1,
                residence().getOriginalBuildingId()
        );
    }

    @Test
    void homelessAgentCanAcquireNewResidence() {

        system.abandonResidence(
                100, 86400, "Home destroyed"
        );

        assertEquals(
                ResidenceSystem.Result.SUCCESS,
                system.relocate(
                        100, 2, 90000, "Found new home"
                )
        );

        assertEquals(2, residence().buildingId());
    }

    @Test
    void temporaryShelterIsReleasedAfterRelocation() {

        system.assignTemporaryShelter(100, 3);

        system.relocate(
                100, 2, 86400, "Found new home"
        );

        assertFalse(residence().hasTemporaryShelter());

        assertFalse(
                occupancy(warehouse)
                        .hasTemporaryOccupant(100)
        );
    }

    @Test
    void relocationHistoryIsRecorded() {

        system.relocate(
                100, 2, 86400, "Relocated"
        );

        var history = residence().getHistory();

        assertEquals(1, history.size());

        assertEquals(
                Long.valueOf(1),
                history.getFirst().previousBuildingId()
        );

        assertEquals(
                Long.valueOf(2),
                history.getFirst().newBuildingId()
        );

        assertEquals(
                "Relocated",
                history.getFirst().reason()
        );
    }

    @Test
    void temporaryOccupantCanBecomeResident() {

        system.assignTemporaryShelter(100, 2);

        system.relocate(
                100, 2, 86400, "Settled permanently"
        );

        assertTrue(
                occupancy(secondHouse).hasResident(100)
        );

        assertFalse(
                occupancy(secondHouse)
                        .hasTemporaryOccupant(100)
        );

        assertEquals(
                1,
                occupancy(secondHouse).getTotalOccupancy()
        );
    }

    private Entity createBuilding(
            long id,
            int residentialCapacity,
            int shelterCapacity
    ) {

        Entity building = new Entity(id);

        building.addComponent(
                new BuildingComponent(
                        "test",
                        "Test Building",
                        10,
                        10
                )
        );

        building.addComponent(
                new StructuralIntegrityComponent(100)
        );

        building.addComponent(
                new BuildingOccupancyComponent(
                        residentialCapacity,
                        shelterCapacity
                )
        );

        world.addEntity(building);

        return building;
    }

    private ResidenceComponent residence() {

        return human.getComponent(
                ResidenceComponent.class
        ).orElseThrow();
    }

    private BuildingOccupancyComponent occupancy(
            Entity building
    ) {

        return building.getComponent(
                BuildingOccupancyComponent.class
        ).orElseThrow();
    }
}
