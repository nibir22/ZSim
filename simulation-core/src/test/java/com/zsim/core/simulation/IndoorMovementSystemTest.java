package com.zsim.core.simulation;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.simulation.systems.IndoorMovementSystem;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IndoorMovementSystemTest {

    private WorldState world;
    private Entity human;

    private final IndoorMovementSystem system =
            new IndoorMovementSystem();

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Indoor Test",
                12345L,
                new TileMap(100, 100, 10)
        );

        Entity house = new Entity(1);

        house.addComponent(
                new BuildingComponent(
                        "house", "Test House", 12, 10
                )
        );

        house.addComponent(
                new PositionComponent(100, 100)
        );

        house.addComponent(
                new StructuralIntegrityComponent(100)
        );

        world.addEntity(house);

        human = new Entity(100);

        human.addComponent(
                new HumanComponent(
                        "James", "Miller", 35
                )
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(105, 105)
        );

        human.addComponent(
                new ResidenceComponent(1)
        );

        human.addComponent(
                new MovementComponent(1.3, 12345L)
        );

        human.addComponent(new ActivityComponent());

        activity().setCurrentActivity(
                ActivityType.RECREATION
        );

        world.addEntity(human);
    }

    @Test
    void movesDuringRecreation() {

        PositionComponent before = position();

        for (long time = 0; time < 60; time++) {
            system.update(world, List.of(human), time, 1);
        }

        assertNotEquals(before, position());
    }

    @Test
    void neverLeavesBuildingDuringIndoorMovement() {

        for (long time = 0; time < 3600; time++) {

            system.update(world, List.of(human), time, 1);

            PositionComponent position = position();

            assertTrue(position.x() >= 100);
            assertTrue(position.x() < 112);

            assertTrue(position.y() >= 100);
            assertTrue(position.y() < 110);
        }
    }

    @Test
    void sleepingHumansRemainStationary() {

        activity().setCurrentActivity(
                ActivityType.SLEEPING
        );

        PositionComponent before = position();

        for (long time = 0; time < 600; time++) {
            system.update(world, List.of(human), time, 1);
        }

        assertEquals(before, position());
    }

    @Test
    void outdoorDestinationsTakePrecedence() {

        human.getComponent(MovementComponent.class)
                .orElseThrow()
                .setDestination(300, 300);

        PositionComponent before = position();

        system.update(world, List.of(human), 1, 1);

        assertEquals(before, position());
    }

    @Test
    void deadHumansDoNotMoveIndoors() {

        human.getComponent(HealthComponent.class)
                .orElseThrow()
                .damage(100);

        PositionComponent before = position();

        system.update(world, List.of(human), 1, 1);

        assertEquals(before, position());
    }

    @Test
    void indoorMovementDoesNotPullOutdoorHumansInside() {

        human.addComponent(
                new PositionComponent(300, 300)
        );

        PositionComponent before = position();

        system.update(world, List.of(human), 1, 1);

        assertEquals(before, position());
    }

    private PositionComponent position() {

        return human.getComponent(PositionComponent.class)
                .orElseThrow();
    }

    private ActivityComponent activity() {

        return human.getComponent(ActivityComponent.class)
                .orElseThrow();
    }
}
