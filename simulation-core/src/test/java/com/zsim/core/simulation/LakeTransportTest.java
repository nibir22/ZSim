package com.zsim.core.simulation;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.simulation.systems.LakeTransportSystem;
import com.zsim.core.simulation.systems.MovementSystem;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LakeTransportTest {

    @Test
    void ferryReturnsForPassengersWhoCannotFitOnTheFirstCrossing() {
        var world = newWorld();
        var route = new LakeFerry(new GridPoint(3, 2), new GridPoint(8, 2));
        route.validate(world.getTileMap());
        var ferry = new Entity(1);
        ferry.addComponent(route);
        ferry.addComponent(LakeFerry.center(world.getTileMap(), route.mainland()));
        world.addEntity(ferry);
        assertTrue(world.hasFerryConnection(new GridPoint(1, 2), new GridPoint(9, 2)));
        assertFalse(world.getTileMap().areConnected(1, 2, 9, 2));

        var people = new ArrayList<Entity>();
        for (long id = 2; id < 7; id++) {
            var human = new Entity(id);
            human.addComponent(new HumanComponent("Test", "Passenger", 35));
            human.addComponent(new HealthComponent());
            human.addComponent(new PositionComponent(25, 25));
            var movement = new MovementComponent(2, id);
            movement.setDestination(105, 25);
            human.addComponent(movement);
            human.addComponent(new NavigationComponent());
            world.addEntity(human);
            people.add(human);
        }
        var walker = new Entity(7);
        walker.addComponent(new ZombieComponent(0));
        walker.addComponent(new PositionComponent(35, 25));
        var zombieMovement = new MovementComponent(1, 7);
        zombieMovement.setDestination(105, 25);
        walker.addComponent(zombieMovement);
        walker.addComponent(new NavigationComponent());
        world.addEntity(walker);
        people.add(walker);

        var chronicle = new EventChronicle();
        var boats = new LakeTransportSystem(world, chronicle);
        var walking = new MovementSystem();
        for (long tick = 1; tick <= 8; tick++) {
            update(world, people, boats, walking, tick);
        }

        assertEquals(4, people.stream().filter(human -> human.hasComponent(FerryPassenger.class)).count());
        for (long tick = 9; tick <= 65; tick++) {
            update(world, people, boats, walking, tick);
        }

        assertEquals(5, chronicle.getTotalEvents());
        for (var human : people.subList(0, 5)) {
            assertFalse(human.hasComponent(FerryPassenger.class));
            assertEquals(105, human.getComponent(PositionComponent.class).orElseThrow().x(), 0.00001);
        }
        assertEquals(35, walker.getComponent(PositionComponent.class).orElseThrow().x());
        assertFalse(walker.hasComponent(FerryPassenger.class));
    }

    @Test
    void cannotCreateAFerryOverDryLand() {
        var route = new LakeFerry(new GridPoint(1, 2), new GridPoint(3, 2));
        assertThrows(IllegalArgumentException.class, () -> route.validate(newWorld().getTileMap()));
    }

    private WorldState newWorld() {
        var map = new TileMap(12, 5, 10);
        for (int x = 4; x <= 7; x++) {
            for (int y = 0; y < 5; y++) {
                map.setTerrain(x, y, TerrainType.WATER);
            }
        }
        return new WorldState("Lake", 1, map);
    }

    private void update(WorldState world, List<Entity> people, LakeTransportSystem boats,
                        MovementSystem walking, long tick) {
        boats.beforeWalking(people, tick);
        walking.update(world, people, 1, tick);
        boats.afterWalking();
    }
}
