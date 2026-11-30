package com.zsim.core.simulation;

import com.zsim.core.time.SimulationClock;
import com.zsim.core.world.WorldState;

import java.util.Objects;

import com.zsim.core.components.HumanComponent;
import com.zsim.core.components.HealthComponent;
import com.zsim.core.components.NeedsComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.simulation.systems.MovementSystem;
import java.util.List;


public final class SimulationEngine {

    private static final double BASE_SECONDS_PER_REAL_SECOND = 60.0;
    private static final long TICK_SECONDS = 1;
    private static final int MAX_TICKS_PER_UPDATE = 1000;

    private final WorldState world;
    private final SimulationClock clock;

    private final MovementSystem movementSystem =
            new MovementSystem();

    private final List<Entity> humans;


    private boolean paused = true;
    private int speed = 1;

    private double accumulatedSeconds = 0;
    private long tickCount = 0;

    public SimulationEngine(
            WorldState world,
            int outbreakAge
    ) {
        this.world = Objects.requireNonNull(world);
        this.clock = new SimulationClock();

        this.humans = world.getEntities().stream()
                .filter(entity ->
                        entity.hasComponent(HumanComponent.class))
                .toList();


        if (outbreakAge < 0) {
            throw new IllegalArgumentException(
                    "Outbreak age cannot be negative."
            );
        }

        clock.advance(
                outbreakAge * SimulationClock.SECONDS_PER_DAY
        );
    }

    public void update(double deltaTime) {

        if (!Double.isFinite(deltaTime) || deltaTime < 0) {
            throw new IllegalArgumentException(
                    "Invalid delta time."
            );
        }

        if (paused) {
            return;
        }

        accumulatedSeconds += deltaTime
                * BASE_SECONDS_PER_REAL_SECOND
                * speed;

        int processedTicks = 0;

        while (accumulatedSeconds >= TICK_SECONDS
                && processedTicks < MAX_TICKS_PER_UPDATE) {

            tick();

            accumulatedSeconds -= TICK_SECONDS;
            processedTicks++;
        }
    }

    private void tick() {

        clock.advance(TICK_SECONDS);

        movementSystem.update(
                humans,
                world.getTileMap(),
                TICK_SECONDS
        );

        // Needs are updated once per simulated minute.
        if (clock.getElapsedSeconds() % 60 == 0) {

            for (Entity human : humans) {

                if (human.getComponent(HealthComponent.class)
                        .orElseThrow().isAlive()) {

                    human.getComponent(NeedsComponent.class)
                            .ifPresent(needs -> needs.update(60));
                }
            }
        }


        // Future simulation systems:
        // - Human movement
        // - Human needs
        // - Human decision-making
        // - Zombie behavior
        // - Infection progression
        // - Environmental events
        // - Resource consumption

        tickCount++;
    }

    public void togglePaused() {
        paused = !paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setSpeed(int speed) {

        if (speed != 1
                && speed != 2
                && speed != 5
                && speed != 10
                && speed != 50) {

            throw new IllegalArgumentException(
                    "Unsupported simulation speed."
            );
        }

        this.speed = speed;
    }

    public int getSpeed() {
        return speed;
    }

    public SimulationClock getClock() {
        return clock;
    }

    public WorldState getWorld() {
        return world;
    }


    public List<Entity> getHumans() {
        return humans;
    }

    public int getHumanCount() {
        return humans.size();
    }

    public long getTickCount() {
        return tickCount;
    }
}
