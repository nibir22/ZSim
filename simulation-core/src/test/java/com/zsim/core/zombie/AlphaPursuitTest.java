package com.zsim.core.zombie;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.navigation.DirectNavigation;
import com.zsim.core.simulation.systems.*;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AlphaPursuitTest {

    private WorldState world;
    private Entity alpha;
    private Entity human;

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Alpha Pursuit Test",
                12345L,
                new TileMap(100, 100, 10)
        );

        alpha = createHuman(1, 100, 100, 3.0);

        alpha.getComponent(HealthComponent.class)
                .orElseThrow()
                .damage(100);

        alpha.addComponent(new ZombieComponent(0));

        alpha.addComponent(
                new ZombieVariantComponent(
                        ZombieVariant.ALPHA
                )
        );

        alpha.addComponent(
                new ZombieHealthComponent(250)
        );

        human = createHuman(2, 120, 100, 1.3);
    }

    @Test
    void alphaUpdatesMovingTargetEverySecond() {

        ZombieBehaviorSystem behavior =
                new ZombieBehaviorSystem();

        InfectionSystem infection =
                new InfectionSystem();

        List<Entity> agents = List.of(alpha, human);

        behavior.update(world, agents, infection, 0);

        human.addComponent(
                new PositionComponent(125, 100)
        );

        behavior.updateAlphas(
                world, agents, infection, 1
        );

        assertEquals(
                125,
                movement(alpha).getDestinationX(),
                0.001
        );
    }

    @Test
    void alphaCanCloseDistanceOnFleeingHuman() {

        ZombieBehaviorSystem behavior =
                new ZombieBehaviorSystem();

        MovementSystem movementSystem =
                new MovementSystem();

        InfectionSystem infection =
                new InfectionSystem();

        List<Entity> agents = List.of(alpha, human);

        double initialDistance = distance();

        for (long time = 0; time < 5; time++) {

            behavior.updateAlphas(
                    world, agents, infection, time
            );

            movementSystem.update(
                    List.of(alpha),
                    world.getTileMap(),
                    1
            );

            PositionComponent previous = position(human);

            human.addComponent(
                    new PositionComponent(
                            previous.x() + 1.95,
                            previous.y()
                    )
            );
        }

        assertTrue(distance() < initialDistance);
    }

    @Test
    void directNavigationWorksOnOpenTerrain() {

        assertTrue(
                DirectNavigation.canTravel(
                        world.getTileMap(),
                        105, 105,
                        145, 105
                )
        );
    }

    @Test
    void directNavigationCannotCrossWater() {

        world.getTileMap().setTerrain(
                12, 10, TerrainType.WATER
        );

        assertFalse(
                DirectNavigation.canTravel(
                        world.getTileMap(),
                        105, 105,
                        145, 105
                )
        );
    }

    @Test
    void alphaCannotSeeHumanInsideAnotherBuilding() {

        Entity building = new Entity(100);

        building.addComponent(
                new PositionComponent(115, 95)
        );

        building.addComponent(
                new BuildingComponent(
                        "house_small",
                        "Test House",
                        15, 15
                )
        );

        world.addEntity(building);

        new ZombieBehaviorSystem().updateAlphas(
                world,
                List.of(alpha, human),
                new InfectionSystem(),
                1
        );

        assertNull(
                alpha.getComponent(ZombieComponent.class)
                        .orElseThrow()
                        .getTargetId()
        );
    }

    private Entity createHuman(
            long id,
            double x,
            double y,
            double speed
    ) {

        Entity entity = new Entity(id);

        entity.addComponent(
                new HumanComponent(
                        "Test", "Human", 35
                )
        );

        entity.addComponent(new HealthComponent());

        entity.addComponent(
                new PositionComponent(x, y)
        );

        entity.addComponent(
                new MovementComponent(speed, id)
        );

        entity.addComponent(new NavigationComponent());
        entity.addComponent(new ActivityComponent());

        world.addEntity(entity);

        return entity;
    }

    private MovementComponent movement(Entity entity) {

        return entity.getComponent(
                MovementComponent.class
        ).orElseThrow();
    }

    private PositionComponent position(Entity entity) {

        return entity.getComponent(
                PositionComponent.class
        ).orElseThrow();
    }

    private double distance() {

        PositionComponent a = position(alpha);
        PositionComponent b = position(human);

        return Math.hypot(
                a.x() - b.x(),
                a.y() - b.y()
        );
    }
}
