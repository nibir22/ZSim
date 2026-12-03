package com.zsim.core.simulation;

import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

import static org.junit.jupiter.api.Assertions.*;

class DesktopTickBudgetTest {

    private static final double FRAME_SECONDS = 1.0 / 60;

    @Test
    void desktopBacklogIsBoundedWhileBatchAdvancementKeepsFullBudget() {
        var desktop = engine(() -> 0);
        desktop.updateForDesktop(60);
        assertEquals(180, desktop.getTickCount());
        assertEquals(180, desktop.getClock().getElapsedSeconds());

        var batch = engine(() -> 0);
        batch.update(60);
        assertEquals(1000, batch.getTickCount());
    }

    @Test
    void desktopHonorsTheSelectedMultiplierWhenTicksAreCheap() {
        var desktop = engine(() -> 0);
        desktop.updateForDesktop(FRAME_SECONDS);
        assertEquals(1, desktop.getTickCount());

        desktop.setSpeed(50);
        desktop.updateForDesktop(FRAME_SECONDS);
        assertEquals(51, desktop.getTickCount());
        assertEquals(51, desktop.getClock().getElapsedSeconds());
    }

    @Test
    void fastForwardAdvancesFurtherWhenTicksOverrunAFrame() {
        var normal = engine(slowTicks());
        var fast = engine(slowTicks());
        fast.setSpeed(50);
        for (int frame = 0; frame < 60; frame++) {
            normal.updateForDesktop(FRAME_SECONDS);
            fast.updateForDesktop(FRAME_SECONDS);
        }
        assertTrue(normal.getTickCount() > 0);
        assertTrue(fast.getTickCount() > normal.getTickCount() * 1.5);
        assertEquals(fast.getTickCount(), fast.getClock().getElapsedSeconds());
        assertTrue(fast.getDesktopPlaybackRate() > normal.getDesktopPlaybackRate());
    }

    @Test
    void switchingSpeedDiscardsQueuedFastForwardTicks() {
        var desktop = engine(slowTicks());
        desktop.setSpeed(50);
        desktop.updateForDesktop(FRAME_SECONDS);
        assertEquals(1, desktop.getTickCount());

        desktop.setSpeed(1);
        desktop.updateForDesktop(0.001);
        assertEquals(1, desktop.getTickCount());
        desktop.updateForDesktop(FRAME_SECONDS);
        assertEquals(2, desktop.getTickCount());
    }

    @Test
    void pausingDiscardsWholeQueuedTicksAndDesktopDebtStaysOutOfBatchUpdates() {
        var desktop = engine(slowTicks());
        desktop.setSpeed(50);
        desktop.updateForDesktop(FRAME_SECONDS);
        desktop.update(0);
        assertEquals(1, desktop.getTickCount());

        desktop.togglePaused();
        desktop.updateForDesktop(1);
        assertEquals(1, desktop.getTickCount());
        desktop.togglePaused();
        desktop.updateForDesktop(0.0001);
        assertEquals(1, desktop.getTickCount());
    }

    private SimulationEngine engine(LongSupplier nanoTime) {
        var engine = new SimulationEngine(new WorldState("Tick budget", 1, new TileMap(4, 4, 10)), 0, nanoTime);
        engine.setPaused(false);
        return engine;
    }

    private LongSupplier slowTicks() {
        var clock = new AtomicLong();
        return () -> clock.getAndAdd(20_000_000);
    }
}
