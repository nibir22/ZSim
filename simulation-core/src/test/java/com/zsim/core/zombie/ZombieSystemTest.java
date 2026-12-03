package com.zsim.core.zombie;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.simulation.SimulationEngine;
import com.zsim.core.simulation.systems.*;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ZombieSystemTest {

    private WorldState world;

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Zombie Test",
                12345L,
                new TileMap(100, 100, 10)
        );
    }

    @Test
    void infectedCorpseDoesNotImmediatelyReanimate() {

        Entity human = createCorpse(1, true);

        new ReanimationSystem().update(
                world,
                List.of(human),
                ZombieConfig.MIN_REANIMATION_DELAY - 1
        );

        assertFalse(
                human.hasComponent(ZombieComponent.class)
        );
    }

    @Test
    void infectedCorpseEventuallyReanimates() {

        Entity human = createCorpse(1, true);

        new ReanimationSystem().update(
                world,
                List.of(human),
                ZombieConfig.MAX_REANIMATION_DELAY
        );

        ZombieComponent zombie = human
                .getComponent(ZombieComponent.class)
                .orElseThrow();

        assertTrue(zombie.isActive());

        assertFalse(
                human.getComponent(HealthComponent.class)
                        .orElseThrow()
                        .isAlive()
        );

        assertEquals(1L, human.getId());

        assertEquals(
                "Test Human",
                human.getComponent(HumanComponent.class)
                        .orElseThrow()
                        .getFullName()
        );
    }

    @Test
    void uninfectedCorpseDoesNotReanimate() {

        Entity human = createCorpse(1, false);

        new ReanimationSystem().update(
                world,
                List.of(human),
                86400
        );

        assertFalse(
                human.hasComponent(ZombieComponent.class)
        );
    }

    @Test
    void corpseOnlyReanimatesOnce() {

        Entity human = createCorpse(1, true);

        ReanimationSystem system =
                new ReanimationSystem();

        system.update(
                world, List.of(human), 600
        );

        ZombieComponent original = human
                .getComponent(ZombieComponent.class)
                .orElseThrow();

        system.update(
                world, List.of(human), 1200
        );

        assertSame(
                original,
                human.getComponent(ZombieComponent.class)
                        .orElseThrow()
        );
    }

    @Test
    void activeZombieCanMove() {

        Entity zombie = createZombie(1);

        zombie.getComponent(MovementComponent.class)
                .orElseThrow()
                .setDestination(205, 105);

        new MovementSystem().update(
                List.of(zombie),
                world.getTileMap(),
                10
        );

        assertTrue(position(zombie).x() > 105);
    }

    @Test
    void destroyedZombieCannotMove() {

        Entity zombie = createZombie(1);

        zombie.getComponent(ZombieComponent.class)
                .orElseThrow()
                .destroy();

        zombie.getComponent(MovementComponent.class)
                .orElseThrow()
                .setDestination(205, 105);

        PositionComponent before = position(zombie);

        new MovementSystem().update(
                List.of(zombie),
                world.getTileMap(),
                10
        );

        assertEquals(before, position(zombie));
    }

    @Test
    void zombiePursuesNearbyHuman() {

        Entity zombie = createZombie(1);

        Entity human = createHuman(2);

        human.addComponent(
                new PositionComponent(120, 105)
        );

        new ZombieBehaviorSystem().update(
                world,
                List.of(zombie, human),
                new InfectionSystem(),
                600
        );

        ZombieComponent state = zombie
                .getComponent(ZombieComponent.class)
                .orElseThrow();

        assertEquals(
                ZombieState.PURSUING,
                state.getState()
        );

        assertEquals(
                Long.valueOf(2),
                state.getTargetId()
        );

        assertTrue(
                zombie.getComponent(MovementComponent.class)
                        .orElseThrow()
                        .hasDestination()
        );
    }

    @Test
    void successfulNonBiteAttackRecordsPhysicalTrauma() {

        Entity zombie = createZombie(1);
        Entity human = createHuman(2);

        // Seed the attack roll to 0.73, a non-bite hit for a walker.
        zombie.getComponent(MovementComponent.class).orElseThrow().getRandom().setSeed(0);

        new ZombieBehaviorSystem().update(
                world, List.of(zombie, human), new InfectionSystem(), 600
        );

        HealthComponent health = human.getComponent(HealthComponent.class).orElseThrow();
        assertEquals(95, health.getHealth());
        assertEquals(List.of(new HealthComponent.Wound(
                HealthComponent.WoundType.TRAUMA, 600, zombie.getId(), 5
        )), health.getWounds());
    }

    @Test
    void repeatedZombieAttacksCanSpreadInfection() {

        Entity zombie = createZombie(1);
        Entity human = createHuman(2);

        ZombieBehaviorSystem behavior =
                new ZombieBehaviorSystem();

        InfectionSystem infection =
                new InfectionSystem();

        for (long time = 600; time < 900; time += 30) {

            behavior.update(
                    world,
                    List.of(zombie, human),
                    infection,
                    time
            );
        }

        assertTrue(
                human.getComponent(HealthComponent.class)
                        .orElseThrow()
                        .isInfected()
        );

        assertTrue(human.getComponent(HealthComponent.class).orElseThrow()
                .getWounds().stream().anyMatch(wound ->
                        wound.type() == HealthComponent.WoundType.BITE && wound.sourceId() == zombie.getId()));

        assertEquals(
                1L,
                human.getComponent(InfectionComponent.class)
                        .orElseThrow()
                        .getSourceId()
                        .orElseThrow()
        );
    }

    @Test
    void humanFleesFromNearbyZombie() {

        Entity zombie = createZombie(1);

        Entity human = createHuman(2);

        human.addComponent(
                new PositionComponent(120, 105)
        );

        new FleeBehaviorSystem().update(
                world,
                List.of(zombie, human),
                600
        );

        assertEquals(
                ActivityType.FLEEING,
                human.getComponent(ActivityComponent.class)
                        .orElseThrow()
                        .getCurrentActivity()
        );

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElseThrow();

        assertTrue(movement.hasDestination());
        assertTrue(movement.getDestinationX() > 120);
    }

    @Test
    void populationStatisticsSeparateAllStates() {

        createHuman(1);

        Entity infected = createHuman(2);

        infected.getComponent(HealthComponent.class)
                .orElseThrow()
                .setInfected(true);

        createCorpse(3, false);

        createZombie(4);

        SimulationEngine engine =
                new SimulationEngine(world, 0);

        var stats = engine.getPopulationStats();

        assertEquals(1, stats.healthy());
        assertEquals(1, stats.infected());
        assertEquals(1, stats.dead());
        assertEquals(1, stats.zombies());

        assertEquals(2, stats.living());
        assertEquals(4, stats.total());
    }

    private Entity createHuman(long id) {

        Entity human = new Entity(id);

        human.addComponent(
                new HumanComponent("Test", "Human", 35)
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(105, 105)
        );

        human.addComponent(
                new MovementComponent(1.3, id)
        );

        human.addComponent(new NavigationComponent());
        human.addComponent(new ActivityComponent());

        world.addEntity(human);

        return human;
    }

    private Entity createCorpse(
            long id,
            boolean infected
    ) {

        Entity human = createHuman(id);

        human.getComponent(HealthComponent.class)
                .orElseThrow()
                .setInfected(infected);

        new DeathSystem().kill(
                world, human, 0, "Test death"
        );

        return human;
    }

    private Entity createZombie(long id) {

        Entity human = createCorpse(id, true);

        new ReanimationSystem().update(
                world,
                List.of(human),
                ZombieConfig.MAX_REANIMATION_DELAY
        );

        return human;
    }

    private PositionComponent position(Entity entity) {

        return entity.getComponent(PositionComponent.class)
                .orElseThrow();
    }
}
