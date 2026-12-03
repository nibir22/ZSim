package com.zsim.core.navigation;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.simulation.systems.MovementSystem;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MovementStabilityTest {

    private TileMap map;
    private Entity human;

    private final MovementSystem system =
            new MovementSystem();

    @BeforeEach
    void setup() {

        map = new TileMap(100, 100, 10);

        human = new Entity(1);

        human.addComponent(
                new HumanComponent("Test", "Human", 35)
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(108, 105)
        );

        human.addComponent(
                new MovementComponent(1.0, 12345L)
        );

        human.addComponent(new NavigationComponent());
    }

    @Test
    void newRouteDoesNotMoveBackwardsToStartingCenter() {

        movement().setDestination(205, 105);

        system.update(List.of(human), map, 1);

        assertTrue(
                position().x() > 108,
                "Agent should move towards the destination."
        );
    }

    @Test
    void recalculatingRouteDoesNotCauseBackwardMovement() {

        movement().setDestination(205, 105);

        for (int i = 0; i < 20; i++) {

            navigation().clear();

            double previousX = position().x();

            system.update(List.of(human), map, 1);

            assertTrue(
                    position().x() >= previousX,
                    "Replanning should not cause backtracking."
            );
        }
    }

    @Test
    void destinationInsideSameTileIsReached() {

        movement().setDestination(109, 105);

        system.update(List.of(human), map, 10);

        assertEquals(109, position().x(), 0.0001);
        assertEquals(105, position().y(), 0.0001);

        assertFalse(movement().hasDestination());
        assertFalse(navigation().hasPath());
    }

    @Test
    void agentStopsAfterReachingDestination() {

        movement().setDestination(125, 105);

        system.update(List.of(human), map, 60);

        assertEquals(125, position().x(), 0.0001);

        assertFalse(movement().hasDestination());

        PositionComponent arrived = position();

        system.update(List.of(human), map, 60);

        assertEquals(arrived, position());
    }

    @Test
    void waterDestinationIsRejected() {

        map.setTerrain(11, 10, TerrainType.WATER);

        movement().setDestination(115, 105);

        PositionComponent before = position();

        system.update(List.of(human), map, 10);

        assertEquals(before, position());
        assertFalse(movement().hasDestination());
    }

    @Test
    void destinationOutsideMapIsRejected() {

        movement().setDestination(-50, 105);

        PositionComponent before = position();

        system.update(List.of(human), map, 10);

        assertEquals(before, position());
        assertFalse(movement().hasDestination());
    }

    @Test
    void stationaryAgentsDoNotReplacePositionComponent() {

        PositionComponent before = position();

        system.update(List.of(human), map, 60);

        assertSame(before, position());
    }

    private PositionComponent position() {

        return human.getComponent(
                PositionComponent.class
        ).orElseThrow();
    }

    private MovementComponent movement() {

        return human.getComponent(
                MovementComponent.class
        ).orElseThrow();
    }

    private NavigationComponent navigation() {

        return human.getComponent(
                NavigationComponent.class
        ).orElseThrow();
    }
}
