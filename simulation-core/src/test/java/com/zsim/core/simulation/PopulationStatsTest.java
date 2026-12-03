package com.zsim.core.simulation;

import com.zsim.core.components.HealthComponent;
import com.zsim.core.components.HumanComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PopulationStatsTest {

    @Test
    void distinguishesHealthyInfectedAndDead() {

        WorldState world = new WorldState(
                "Population Test",
                12345L,
                new TileMap(10, 10, 10)
        );

        world.addEntity(
                createHuman(1, false, false)
        );

        world.addEntity(
                createHuman(2, true, false)
        );

        world.addEntity(
                createHuman(3, false, true)
        );

        world.addEntity(
                createHuman(4, true, true)
        );

        SimulationEngine engine =
                new SimulationEngine(world, 0);

        var stats = engine.getPopulationStats();

        assertEquals(2, stats.living());
        assertEquals(1, stats.healthy());
        assertEquals(1, stats.infected());
        assertEquals(2, stats.dead());
        assertEquals(4, stats.total());

        assertEquals(
                50.0,
                stats.infectionPercentage()
        );
    }

    @Test
    void emptyPopulationHasZeroInfectionPercentage() {

        WorldState world = new WorldState(
                "Empty World",
                12345L,
                new TileMap(10, 10, 10)
        );

        SimulationEngine engine =
                new SimulationEngine(world, 0);

        var stats = engine.getPopulationStats();

        assertEquals(0, stats.total());

        assertEquals(
                0.0,
                stats.infectionPercentage()
        );
    }

    private Entity createHuman(
            long id,
            boolean infected,
            boolean dead
    ) {

        Entity human = new Entity(id);

        human.addComponent(
                new HumanComponent(
                        "Test", "Human", 35
                )
        );

        HealthComponent health =
                new HealthComponent();

        health.setInfected(infected);

        if (dead) {
            health.damage(100);
        }

        human.addComponent(health);

        return human;
    }
}
