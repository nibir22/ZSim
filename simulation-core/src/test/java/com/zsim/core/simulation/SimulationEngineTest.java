package com.zsim.core.simulation;

import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SimulationEngineTest {

    private SimulationEngine createEngine(int age) {

        WorldState world = new WorldState(
                "Test World",
                12345L,
                new TileMap(10, 10, 10)
        );

        return new SimulationEngine(world, age);
    }

    @Test
    void simulationStartsPaused() {

        SimulationEngine engine = createEngine(0);

        assertTrue(engine.isPaused());
    }

    @Test
    void pausedSimulationDoesNotAdvance() {

        SimulationEngine engine = createEngine(0);

        engine.update(10);

        assertEquals(
                0,
                engine.getClock().getElapsedSeconds()
        );
    }

    @Test
    void normalSpeedAdvancesOneMinutePerSecond() {

        SimulationEngine engine = createEngine(0);

        engine.setPaused(false);
        engine.update(1);

        assertEquals(
                60,
                engine.getClock().getElapsedSeconds()
        );

        assertEquals(60, engine.getTickCount());
    }

    @Test
    void acceleratedSpeedAdvancesFaster() {

        SimulationEngine engine = createEngine(0);

        engine.setSpeed(5);
        engine.setPaused(false);

        engine.update(1);

        assertEquals(
                300,
                engine.getClock().getElapsedSeconds()
        );
    }

    @Test
    void outbreakAgeSetsInitialClock() {

        SimulationEngine engine = createEngine(14);

        assertEquals(
                14L * 86400,
                engine.getClock().getElapsedSeconds()
        );
    }

    @Test
    void rejectsUnsupportedSpeed() {

        SimulationEngine engine = createEngine(0);

        assertThrows(
                IllegalArgumentException.class,
                () -> engine.setSpeed(3)
        );
    }

    @Test
    void accumulatedTimeIsPreserved() {

        SimulationEngine engine = createEngine(0);

        engine.setPaused(false);

        engine.update(0.125);
        engine.update(0.125);

        assertEquals(
                15,
                engine.getClock().getElapsedSeconds()
        );
    }
}
