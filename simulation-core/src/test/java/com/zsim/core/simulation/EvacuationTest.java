package com.zsim.core.simulation;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.social.RelationshipType;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.definitions.EvacuationExit;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EvacuationTest {

    @Test
    void threatenedFamilyTravelsToTheExitAndRemainsInTheObserverRecord() {
        var map = new TileMap(20, 8, 10);
        for (int x = 0; x < map.getWidth(); x++) {
            map.setTerrain(x, 4, TerrainType.ROAD);
        }
        var exit = new EvacuationExit("Eastern exit", 19, 4);
        var world = new WorldState("Evacuation", 1, map, List.of(exit));

        var home = new Entity(10);
        home.addComponent(new BuildingComponent("house", "Home", 10, 10));
        home.addComponent(new PositionComponent(80, 40));
        home.addComponent(new StructuralIntegrityComponent(100));
        var occupants = new BuildingOccupancyComponent(3, 5);
        home.addComponent(occupants);
        world.addEntity(home);

        Entity adult = resident(world, 1, 34, 86);
        Entity child = resident(world, 2, 10, 87);
        occupants.addResident(adult.getId());
        occupants.addResident(child.getId());

        var memories = new ThreatComponent();
        memories.rememberDanger(86, 45, 0);
        adult.addComponent(memories);
        var family = new RelationshipComponent();
        family.addRelationship(adult.getId(), RelationshipType.PARENT, 1);
        child.addComponent(family);

        var engine = new SimulationEngine(world, 0);
        assertEquals(ActivityType.EVACUATING, adult.getComponent(ActivityComponent.class).orElseThrow().getIntendedActivity());
        assertEquals(ActivityType.FOLLOWING_FAMILY, child.getComponent(ActivityComponent.class)
                .orElseThrow().getIntendedActivity());
        engine.setPaused(false);
        for (int tick = 0; tick < 300 && world.getEvacuatedCount() < 2; tick++) {
            engine.update(1.0 / 60);
        }

        assertEquals(2, world.getEvacuatedCount());
        assertEquals(0, occupants.getResidentCount());
        assertTrue(engine.getHumans().isEmpty());
        assertEquals(2, engine.getHumanCount());
        assertEquals(2, engine.getPopulationStats().evacuated());
        assertEquals(2, engine.getPopulationStats().total());
        assertEquals(0, engine.getPopulationStats().living());
        assertTrue(world.getEntity(child.getId()).isEmpty());
        assertSame(child, world.getRecordedEntity(child.getId()).orElseThrow());
        assertEquals(exit.name(), child.getComponent(EvacuatedComponent.class).orElseThrow().exitName());
        assertEquals(2, engine.getChronicle().getEvents().stream()
                .filter(event -> event.description().contains("escaped the county")).count());
    }

    private Entity resident(WorldState world, long id, int age, double x) {
        var human = new Entity(id);
        human.addComponent(new HumanComponent("Test", "Family", age));
        human.addComponent(new PositionComponent(x, 45));
        human.addComponent(new HealthComponent());
        human.addComponent(new ResidenceComponent(10));
        human.addComponent(new ActivityComponent());
        human.addComponent(new NavigationComponent());
        human.addComponent(new MovementComponent(1.3, id));
        human.addComponent(new NeedsComponent(0, 0, 0));
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        var supplies = new InventoryComponent();
        supplies.add(ResourceType.FOOD, 10);
        supplies.add(ResourceType.WATER, 12);
        human.addComponent(supplies);
        world.addEntity(human);
        return human;
    }
}
