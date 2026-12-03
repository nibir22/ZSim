package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.resources.LootTable;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.buildings.BuildingTemplate;
import com.zsim.core.world.buildings.BuildingTemplateRegistry;
import com.zsim.core.world.buildings.BuildingType;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OccupationReachabilityTest {

    @Test
    void jobsNeedNearbyReachableWorkplaces() {
        var terrain = new TileMap(80, 5, 50);
        for (int x = 0; x < terrain.getWidth(); x++) {
            terrain.setTerrain(x, 2, TerrainType.WATER);
        }
        var world = new WorldState("Reachable workplaces", 42, terrain);
        var registry = new BuildingTemplateRegistry();
        registry.register(new BuildingTemplate("office", "Office", BuildingType.OTHER,
                20, 20, 0, 40, new LootTable(List.of())));

        addOffice(world, 1, 200, 150);
        addOffice(world, 2, 300, 50);
        addOffice(world, 3, 3800, 50);

        var residents = new ArrayList<Entity>();
        for (long id = 100; id < 120; id++) {
            var resident = new Entity(id);
            resident.addComponent(new HumanComponent("Test", "Resident", 35));
            resident.addComponent(new SkillComponent());
            resident.addComponent(new PositionComponent(100, 50));
            world.addEntity(resident);
            residents.add(resident);
        }

        new OccupationGenerator(registry).generate(world);

        List<Long> jobs = residents.stream()
                .flatMap(resident -> resident.getComponent(OccupationComponent.class).stream())
                .flatMapToLong(occupation -> occupation.getWorkplaceId().stream())
                .boxed().toList();
        assertFalse(jobs.isEmpty());
        assertTrue(jobs.stream().allMatch(id -> id == 2));
    }

    private void addOffice(WorldState world, long id, double x, double y) {
        var office = new Entity(id);
        office.addComponent(new BuildingComponent("office", "Office", 20, 20));
        office.addComponent(new PositionComponent(x, y));
        office.addComponent(new StructuralIntegrityComponent(100));
        world.addEntity(office);
    }
}
