package com.zsim.core.navigation;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.simulation.systems.MovementSystem;
import com.zsim.core.stamina.StaminaModel;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IntelligentNavigationTest {

    @Test
    void civilianPrefersConnectedRoadNetwork() {

        TileMap map = roadMap();

        var path = new Pathfinder().findPath(
                map,
                new GridPoint(1, 3),
                new GridPoint(13, 3),
                NavigationProfile.CIVILIAN
        );

        assertFalse(path.isEmpty());

        assertTrue(path.stream().allMatch(
                point -> map.getTerrain(
                        point.x(), point.y()
                ) == TerrainType.ROAD
        ));
    }

    @Test
    void fleeingHumanCanTakeGrassShortcut() {

        TileMap map = roadMap();

        var path = new Pathfinder().findPath(
                map,
                new GridPoint(1, 3),
                new GridPoint(13, 3),
                NavigationProfile.FLEEING
        );

        assertEquals(13, path.size());

        assertTrue(path.stream().anyMatch(
                point -> map.getTerrain(
                        point.x(), point.y()
                ) == TerrainType.GRASS
        ));
    }

    @Test
    void navigationCanExcludeKnownObstacles() {

        TileMap map = new TileMap(10, 10, 10);

        var path = new Pathfinder().findPath(
                map,
                new GridPoint(0, 4),
                new GridPoint(9, 4),
                NavigationProfile.CIVILIAN,
                point -> !(point.x() == 4
                        && point.y() >= 3
                        && point.y() <= 5)
        );

        assertFalse(path.isEmpty());

        assertTrue(path.stream().noneMatch(
                point -> point.x() == 4
                        && point.y() >= 3
                        && point.y() <= 5
        ));
    }

    @Test
    void actualCivilianMovementUsesRoadProfile() {

        WorldState world = new WorldState(
                "Road Test", 123, roadMap()
        );

        Entity human = createHuman(1, 15, 35);

        world.addEntity(human);

        movement(human).setDestination(135, 35);

        new MovementSystem().update(
                world, List.of(human), 1, 0
        );

        var path = human
                .getComponent(NavigationComponent.class)
                .orElseThrow()
                .getRemainingPath();

        assertFalse(path.isEmpty());

        assertTrue(path.stream().allMatch(
                point -> world.getTileMap().getTerrain(
                        point.x(), point.y()
                ) == TerrainType.ROAD
        ));
    }

    @Test
    void humanLearnsToNavigateAroundBuilding() {

        WorldState world = new WorldState(
                "Obstacle Test",
                123,
                new TileMap(30, 20, 10)
        );

        Entity human = createHuman(1, 95, 105);

        Entity house = createHouse(100, false);

        world.addEntity(human);
        world.addEntity(house);

        movement(human).setDestination(155, 105);

        MovementSystem system = new MovementSystem();

        for (long time = 0;
             time < 150
                     && movement(human).hasDestination();
             time++) {

            system.update(
                    world, List.of(human), 1, time
            );

            PositionComponent p = position(human);

            boolean insideHouse =
                    p.x() >= 100 && p.x() < 120
                    && p.y() >= 90 && p.y() < 110;

            assertFalse(insideHouse);
        }

        assertEquals(
                155, position(human).x(), 0.01
        );

        assertEquals(
                105, position(human).y(), 0.01
        );

        assertTrue(
                human.getComponent(
                        RouteMemoryComponent.class
                ).orElseThrow()
                        .getKnownObstacleCount() > 0
        );
    }

    @Test
    void distantObstaclesAreNotAutomaticallyKnown() {

        WorldState world = new WorldState(
                "Knowledge Test",
                123,
                new TileMap(30, 20, 10)
        );

        Entity human = createHuman(1, 15, 105);

        world.addEntity(human);
        world.addEntity(createHouse(100, true));

        movement(human).setDestination(155, 105);

        new MovementSystem().update(
                world, List.of(human), 1, 0
        );

        assertEquals(
                0,
                human.getComponent(
                        RouteMemoryComponent.class
                ).orElseThrow()
                        .getKnownObstacleCount()
        );
    }

    @Test
    void humanRemembersInaccessibleDestination() {

        WorldState world = new WorldState(
                "Barricade Test",
                123,
                new TileMap(30, 20, 10)
        );

        Entity human = createHuman(1, 95, 105);

        Entity house = createHouse(100, true);

        world.addEntity(human);
        world.addEntity(house);

        movement(human).setDestination(110, 105);

        MovementSystem system = new MovementSystem();

        for (long time = 0; time < 30; time++) {

            system.update(
                    world, List.of(human), 1, time
            );
        }

        assertFalse(movement(human).hasDestination());

        assertTrue(
                human.getComponent(
                        RouteMemoryComponent.class
                ).orElseThrow()
                        .isGoalBlocked(100, 30)
        );

        assertTrue(position(human).x() < 100);

        assertEquals(
                60,
                house.getComponent(
                        FortificationComponent.class
                ).orElseThrow().getDurability(),
                0.001
        );
    }

    @Test
    void forestRunningConsumesMoreStaminaThanRoad() {

        Entity roadRunner = createHuman(1, 15, 15);
        Entity forestRunner = createHuman(2, 15, 15);

        TileMap road = uniformMap(TerrainType.ROAD);
        TileMap forest = uniformMap(TerrainType.FOREST);

        for (Entity human : List.of(
                roadRunner, forestRunner
        )) {

            human.getComponent(ActivityComponent.class)
                    .orElseThrow()
                    .setCurrentActivity(
                            ActivityType.FLEEING
                    );

            movement(human).setDestination(250, 15);
        }

        MovementSystem system = new MovementSystem();

        for (int i = 0; i < 20; i++) {

            system.update(
                    List.of(roadRunner), road, 1
            );

            system.update(
                    List.of(forestRunner), forest, 1
            );
        }

        assertTrue(
                StaminaModel.getOrCreate(roadRunner)
                        .getStamina()
                >
                StaminaModel.getOrCreate(forestRunner)
                        .getStamina()
        );
    }

    private TileMap roadMap() {

        TileMap map = new TileMap(15, 7, 10);

        for (int x = 1; x <= 13; x++) {

            map.setTerrain(
                    x, 1, TerrainType.ROAD
            );
        }

        for (int y = 1; y <= 3; y++) {

            map.setTerrain(
                    1, y, TerrainType.ROAD
            );

            map.setTerrain(
                    13, y, TerrainType.ROAD
            );
        }

        return map;
    }

    private TileMap uniformMap(TerrainType terrain) {

        TileMap map = new TileMap(30, 20, 10);

        for (int y = 0; y < map.getHeight(); y++) {

            for (int x = 0; x < map.getWidth(); x++) {

                map.setTerrain(x, y, terrain);
            }
        }

        return map;
    }

    private Entity createHuman(
            long id,
            double x,
            double y
    ) {

        Entity human = new Entity(id);

        human.addComponent(
                new HumanComponent(
                        "Test", "Human", 30
                )
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(x, y)
        );

        human.addComponent(
                new MovementComponent(1.3, id)
        );

        human.addComponent(new NavigationComponent());
        human.addComponent(new ActivityComponent());

        return human;
    }

    private Entity createHouse(
            long id,
            boolean barricaded
    ) {

        Entity house = new Entity(id);

        house.addComponent(
                new BuildingComponent(
                        "house_small",
                        "Test House",
                        20, 20
                )
        );

        house.addComponent(
                new PositionComponent(100, 90)
        );

        house.addComponent(
                new StructuralIntegrityComponent(100)
        );

        house.addComponent(
                new FortificationComponent(
                        barricaded, false
                )
        );

        return house;
    }

    private MovementComponent movement(Entity human) {

        return human
                .getComponent(MovementComponent.class)
                .orElseThrow();
    }

    private PositionComponent position(Entity human) {

        return human
                .getComponent(PositionComponent.class)
                .orElseThrow();
    }
}
