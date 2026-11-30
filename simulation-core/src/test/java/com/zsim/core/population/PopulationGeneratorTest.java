package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldInitializer;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.buildings.DefaultBuildingTemplates;
import com.zsim.core.world.providers.TemplateWorldProvider;
import com.zsim.core.simulation.SimulationEngine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PopulationGeneratorTest {

    private WorldState createWorld(long seed) {

        var registry = DefaultBuildingTemplates.createRegistry();

        var definition = new TemplateWorldProvider()
                .createWorld();

        WorldState world = new WorldInitializer(registry)
                .initialize(definition, seed, 0);

        new PopulationGenerator(registry)
                .generate(world, 250);

        return world;
    }

    private List<Entity> humans(WorldState world) {

        return world.getEntities().stream()
                .filter(e -> e.hasComponent(HumanComponent.class))
                .toList();
    }

    @Test
    void generatesHumanPopulation() {

        WorldState world = createWorld(12345);

        assertFalse(humans(world).isEmpty());

        assertTrue(humans(world).size() <= 250);
    }

    @Test
    void everyHumanHasAResidence() {

        WorldState world = createWorld(12345);

        for (Entity human : humans(world)) {

            ResidenceComponent residence = human
                    .getComponent(ResidenceComponent.class)
                    .orElseThrow();

            assertTrue(
                    world.getEntity(residence.buildingId())
                            .isPresent()
            );
        }
    }

    @Test
    void residentialCapacityIsRespected() {

        WorldState world = createWorld(12345);

        var registry = DefaultBuildingTemplates.createRegistry();

        var occupancy = new java.util.HashMap<Long, Integer>();

        for (Entity human : humans(world)) {

            long homeId = human
                    .getComponent(ResidenceComponent.class)
                    .orElseThrow()
                    .buildingId();

            occupancy.merge(homeId, 1, Integer::sum);
        }

        for (var entry : occupancy.entrySet()) {

            BuildingComponent building = world
                    .getEntity(entry.getKey())
                    .orElseThrow()
                    .getComponent(BuildingComponent.class)
                    .orElseThrow();

            int capacity = registry
                    .get(building.templateId())
                    .residentialCapacity();

            assertTrue(entry.getValue() <= capacity);
        }
    }

    @Test
    void sameSeedProducesSamePopulation() {

        var first = humans(createWorld(12345));
        var second = humans(createWorld(12345));

        assertEquals(first.size(), second.size());

        for (int i = 0; i < first.size(); i++) {

            assertEquals(
                    first.get(i).getId(),
                    second.get(i).getId()
            );

            assertEquals(
                    first.get(i).getComponent(HumanComponent.class),
                    second.get(i).getComponent(HumanComponent.class)
            );

            assertEquals(
                    first.get(i).getComponent(PositionComponent.class),
                    second.get(i).getComponent(PositionComponent.class)
            );
        }
    }

    @Test
    void humansMoveWhenSimulationRuns() {

        WorldState world = createWorld(12345);

        SimulationEngine engine =
                new SimulationEngine(world, 0);

        var before = engine.getHumans().stream()
                .map(e -> e.getComponent(PositionComponent.class)
                        .orElseThrow())
                .toList();

        engine.setPaused(false);
        engine.update(1);

        var after = engine.getHumans().stream()
                .map(e -> e.getComponent(PositionComponent.class)
                        .orElseThrow())
                .toList();

        assertNotEquals(before, after);
    }

    @Test
    void humansDoNotMoveWhilePaused() {

        WorldState world = createWorld(12345);

        SimulationEngine engine =
                new SimulationEngine(world, 0);

        var before = engine.getHumans().stream()
                .map(e -> e.getComponent(PositionComponent.class)
                        .orElseThrow())
                .toList();

        engine.update(1);

        var after = engine.getHumans().stream()
                .map(e -> e.getComponent(PositionComponent.class)
                        .orElseThrow())
                .toList();

        assertEquals(before, after);
    }
}
