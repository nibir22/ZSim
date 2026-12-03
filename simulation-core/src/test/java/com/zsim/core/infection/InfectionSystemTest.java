package com.zsim.core.infection;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.simulation.systems.InfectionSystem;
import com.zsim.core.simulation.systems.OutbreakSystem;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;

class InfectionSystemTest {

    private WorldState world;
    private Entity human;

    private final InfectionSystem system =
            new InfectionSystem();

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Infection Test",
                12345L,
                new TileMap(10, 10, 10)
        );

        human = createHuman(1);

        world.addEntity(human);
    }

    @Test
    void infectionMarksHumanAsInfected() {

        assertTrue(
                system.infect(world, human, 0, null)
        );

        assertTrue(health().isInfected());

        assertTrue(
                human.hasComponent(InfectionComponent.class)
        );
    }

    @Test
    void duplicateInfectionIsRejected() {

        assertTrue(
                system.infect(world, human, 0, null)
        );

        assertFalse(
                system.infect(world, human, 60, null)
        );
    }

    @Test
    void deadHumanCannotBecomeInfected() {

        health().damage(100);

        assertFalse(
                system.infect(world, human, 0, null)
        );
    }

    @Test
    void incubationDoesNotImmediatelyDamageHealth() {

        system.infect(world, human, 0, null);

        system.update(world, List.of(human), 60);

        assertEquals(100.0, health().getHealth());

        assertEquals(
                InfectionStage.INCUBATING,
                infection().getStage(60)
        );
    }

    @Test
    void symptomaticInfectionDamagesHealth() {

        system.infect(world, human, 0, null);

        long time = infection().symptomTime();

        system.update(world, List.of(human), time);

        assertTrue(health().getHealth() < 100);
        assertTrue(health().isAlive());
    }

    @Test
    void terminalInfectionCausesDeath() {

        system.infect(world, human, 0, null);

        long time = infection().terminalTime();

        system.update(world, List.of(human), time);

        assertFalse(health().isAlive());

        DeathComponent death = human
                .getComponent(DeathComponent.class)
                .orElseThrow();

        assertEquals("Zombie infection", death.cause());
        assertEquals(time, death.simulationTime());
    }

    @Test
    void infectionSourceIsPreserved() {

        system.infect(world, human, 0, 99L);

        assertEquals(
                99L,
                infection().getSourceId().orElseThrow()
        );
    }

    @Test
    void patientZeroHasNoSource() {

        system.infect(world, human, 0, null);

        assertTrue(
                infection().getSourceId().isEmpty()
        );
    }

    @Test
    void infectionProgressIsClamped() {

        system.infect(world, human, 100, null);

        assertEquals(0.0, infection().getProgress(0));

        assertEquals(
                1.0,
                infection().getProgress(
                        infection().terminalTime() + 100
                )
        );
    }

    @Test
    void outbreakDoesNotStartBeforeDelay() {

        OutbreakSystem outbreak =
                new OutbreakSystem(0);

        outbreak.update(
                world,
                List.of(human),
                system,
                InfectionConfig.OUTBREAK_DELAY - 1
        );

        assertFalse(outbreak.hasStarted());
        assertFalse(health().isInfected());
    }

    @Test
    void outbreakStartsOnlyOnce() {

        List<Entity> humans = LongStream
                .rangeClosed(2, 20)
                .mapToObj(this::createHuman)
                .toList();

        humans.forEach(world::addEntity);

        OutbreakSystem outbreak =
                new OutbreakSystem(0);

        outbreak.update(
                world,
                humans,
                system,
                InfectionConfig.OUTBREAK_DELAY
        );

        outbreak.update(
                world,
                humans,
                system,
                InfectionConfig.OUTBREAK_DELAY + 3600
        );

        long infected = humans.stream()
                .filter(entity -> entity
                        .getComponent(HealthComponent.class)
                        .orElseThrow()
                        .isInfected())
                .count();

        assertTrue(outbreak.hasStarted());

        assertEquals(
                InfectionConfig.INITIAL_INFECTED,
                infected
        );
    }

    @Test
    void sameSeedProducesSamePatientZero() {

        assertEquals(
                generatePatientZero(482910L),
                generatePatientZero(482910L)
        );
    }

    private long generatePatientZero(long seed) {

        WorldState testWorld = new WorldState(
                "Seed Test",
                seed,
                new TileMap(10, 10, 10)
        );

        List<Entity> humans = LongStream
                .rangeClosed(1, 20)
                .mapToObj(this::createHuman)
                .toList();

        humans.forEach(testWorld::addEntity);

        OutbreakSystem outbreak =
                new OutbreakSystem(0);

        outbreak.update(
                testWorld,
                humans,
                system,
                InfectionConfig.OUTBREAK_DELAY
        );

        return humans.stream()
                .filter(entity -> entity
                        .getComponent(HealthComponent.class)
                        .orElseThrow()
                        .isInfected())
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private Entity createHuman(long id) {

        Entity entity = new Entity(id);

        entity.addComponent(
                new HumanComponent(
                        "Test", "Human", 35
                )
        );

        entity.addComponent(new HealthComponent());

        entity.addComponent(
                new ScheduleComponent(
                        1320, 420, -1, -1
                )
        );

        return entity;
    }

    private HealthComponent health() {

        return human.getComponent(HealthComponent.class)
                .orElseThrow();
    }

    private InfectionComponent infection() {

        return human.getComponent(InfectionComponent.class)
                .orElseThrow();
    }
}
