package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.resources.LootTable;
import com.zsim.core.world.WorldInitializer;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.buildings.BuildingFactory;
import com.zsim.core.world.buildings.BuildingTemplate;
import com.zsim.core.world.buildings.BuildingTemplateRegistry;
import com.zsim.core.world.buildings.BuildingType;
import com.zsim.core.world.buildings.DefaultBuildingTemplates;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.world.providers.TemplateWorldProvider;
import com.zsim.core.simulation.SimulationEngine;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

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
    void apartmentsHouseSeparateFamiliesWithinOneBuilding() {
        var template = new BuildingTemplate("apartment", "Apartments", BuildingType.APARTMENT,
                36, 30, 32, 0, new LootTable(List.of()), false, 8);
        var registry = new BuildingTemplateRegistry();
        registry.register(template);
        var world = new WorldState("Apartment test", 12345L, new TileMap(10, 10, 10));
        var factory = new BuildingFactory(new SeedManager(world.getSeed()));
        world.addEntity(factory.create(1, template, 10, 10));
        world.addEntity(factory.create(2, template, 50, 50));

        int population = new PopulationGenerator(registry).generate(world, 64);
        var households = humans(world).stream().collect(Collectors.groupingBy(
                agent -> agent.getComponent(HouseholdComponent.class).orElseThrow().householdId()
        ));

        assertTrue(population > 8, "Each block should house several independent households");
        assertTrue(population <= 64);
        assertEquals(16, households.size());
        for (var residents : households.values()) {
            assertTrue(residents.size() <= 4);
            var ids = residents.stream().map(Entity::getId).collect(Collectors.toSet());
            long home = residents.getFirst().getComponent(ResidenceComponent.class).orElseThrow().buildingId();
            for (Entity resident : residents) {
                assertEquals(home, resident.getComponent(ResidenceComponent.class).orElseThrow().buildingId());
                assertTrue(resident.getComponent(RelationshipComponent.class).orElseThrow().getRelationships()
                        .stream().allMatch(relationship -> ids.contains(relationship.getTargetId())));
            }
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

        var world = new com.zsim.core.world.WorldState(
                "Movement Test",
                12345L,
                new com.zsim.core.world.terrain.TileMap(
                        100, 100, 10
                )
        );

        var human = new com.zsim.core.entities.Entity(1);

        human.addComponent(
                new com.zsim.core.components.HumanComponent(
                        "James", "Miller", 35
                )
        );

        human.addComponent(
                new com.zsim.core.components.HealthComponent()
        );

        human.addComponent(
                new com.zsim.core.components.PositionComponent(
                        105, 105
                )
        );

        var movement =
                new com.zsim.core.components.MovementComponent(
                        1.3, 12345L
                );

        movement.setDestination(205, 105);

        human.addComponent(movement);

        human.addComponent(
                new com.zsim.core.components.NavigationComponent()
        );

        world.addEntity(human);

        var engine =
                new com.zsim.core.simulation.SimulationEngine(
                        world, 0
                );

        var before = human.getComponent(
                com.zsim.core.components.PositionComponent.class
        ).orElseThrow();

        engine.setPaused(false);
        engine.update(1.0);

        var after = human.getComponent(
                com.zsim.core.components.PositionComponent.class
        ).orElseThrow();

        assertTrue(after.x() > before.x());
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
