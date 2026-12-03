package com.zsim.core.zombie;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.simulation.systems.*;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ThreatBehaviorTest {

    private WorldState world;

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Threat Behavior Test",
                12345L,
                new TileMap(100, 100, 10)
        );
    }

    @Test
    void rememberedDangerSurvivesLossOfSight() {

        ThreatComponent threat = new ThreatComponent();

        threat.observe(1, 100, 100, 0);

        threat.beginRefuge(60);

        assertTrue(
                threat.isDangerous(100, 100, 120)
        );

        assertTrue(threat.isTakingRefuge());
    }

    @Test
    void threatMemoriesEventuallyExpire() {

        ThreatComponent threat = new ThreatComponent();

        threat.rememberDanger(100, 100, 0);

        threat.forgetExpired(
                ThreatComponent.MEMORY_DURATION
        );

        assertFalse(
                threat.isDangerous(
                        100,
                        100,
                        ThreatComponent.MEMORY_DURATION
                )
        );

        assertTrue(threat.getMemories().isEmpty());
    }

    @Test
    void dangerMemoryRemainsAfterRecovery() {

        ThreatComponent threat = new ThreatComponent();

        threat.observe(1, 100, 100, 0);

        threat.resumeNormal();

        assertFalse(threat.isFleeing());

        assertTrue(
                threat.isDangerous(100, 100, 60)
        );
    }

    @Test
    void dangerMemoryHasBoundedStorage() {

        ThreatComponent threat = new ThreatComponent();

        for (int i = 0; i < 100; i++) {

            threat.rememberDanger(
                    i * 100,
                    100,
                    i
            );
        }

        assertTrue(
                threat.getMemories().size() <= 16
        );
    }

    @Test
    void humanCompletesEscapeAfterLosingSight() {

        Entity human = createHuman(1, 120, 105);
        Entity zombie = createZombie(2, 105, 105);

        FleeBehaviorSystem system =
                new FleeBehaviorSystem();

        system.update(
                world, List.of(human, zombie), 0
        );

        assertTrue(movement(human).hasDestination());

        double destinationX =
                movement(human).getDestinationX();

        double destinationY =
                movement(human).getDestinationY();

        zombie.addComponent(
                new PositionComponent(500, 500)
        );

        system.update(
                world, List.of(human, zombie), 60
        );

        assertTrue(threat(human).isActivelyFleeing());

        assertEquals(
                destinationX,
                movement(human).getDestinationX()
        );

        assertEquals(
                destinationY,
                movement(human).getDestinationY()
        );
    }

    @Test
    void humanDoesNotForgetDangerAfterThirtySeconds() {

        Entity human = createHuman(1, 120, 105);
        Entity zombie = createZombie(2, 105, 105);

        FleeBehaviorSystem system =
                new FleeBehaviorSystem();

        system.update(
                world, List.of(human, zombie), 0
        );

        human.addComponent(
                new PositionComponent(200, 105)
        );

        movement(human).clearDestination();

        zombie.addComponent(
                new PositionComponent(500, 500)
        );

        system.update(
                world, List.of(human, zombie), 60
        );

        assertTrue(threat(human).isTakingRefuge());

        system.update(
                world, List.of(human, zombie), 120
        );

        assertTrue(threat(human).isFleeing());

        assertEquals(
                ActivityType.SEEKING_SHELTER,
                human.getComponent(ActivityComponent.class)
                        .orElseThrow()
                        .getCurrentActivity()
        );
    }

    @Test
    void humanDoesNotReturnToDangerousHome() {

        Entity house = new Entity(100);

        house.addComponent(
                new PositionComponent(100, 100)
        );

        house.addComponent(
                new BuildingComponent(
                        "house", "Test House", 12, 10
                )
        );

        world.addEntity(house);

        Entity human = createHuman(1, 200, 105);

        human.addComponent(
                new ResidenceComponent(100)
        );

        ThreatComponent threat = new ThreatComponent();

        threat.observe(2, 105, 105, 0);

        threat.beginRefuge(0);

        human.addComponent(threat);

        FleeBehaviorSystem system =
                new FleeBehaviorSystem();

        system.update(
                world,
                List.of(human),
                ThreatComponent.REFUGE_DURATION + 60
        );

        assertTrue(threat.isTakingRefuge());

        assertFalse(movement(human).hasDestination());
    }

    @Test
    void humanCanRecoverAfterDangerMemoryExpires() {

        Entity human = createHuman(1, 200, 105);

        ThreatComponent threat = new ThreatComponent();

        threat.observe(2, 105, 105, 0);

        threat.beginRefuge(0);

        human.addComponent(threat);

        new FleeBehaviorSystem().update(
                world,
                List.of(human),
                ThreatComponent.MEMORY_DURATION + 60
        );

        assertEquals(
                ThreatComponent.State.NORMAL,
                threat.getState()
        );
    }

    @Test
    void zombieRetainsExistingVisibleTarget() {

        Entity zombie = createZombie(1, 105, 105);

        Entity first = createHuman(2, 120, 105);
        Entity second = createHuman(3, 140, 105);

        ZombieBehaviorSystem behavior =
                new ZombieBehaviorSystem();

        InfectionSystem infection =
                new InfectionSystem();

        behavior.update(
                world,
                List.of(zombie, first, second),
                infection,
                0
        );

        ZombieComponent state = zombie
                .getComponent(ZombieComponent.class)
                .orElseThrow();

        assertEquals(
                Long.valueOf(2),
                state.getTargetId()
        );

        second.addComponent(
                new PositionComponent(110, 105)
        );

        behavior.update(
                world,
                List.of(zombie, first, second),
                infection,
                5
        );

        assertEquals(
                Long.valueOf(2),
                state.getTargetId()
        );
    }

    @Test
    void zombieCanAcquireNewTargetAfterLosingPrevious() {

        Entity zombie = createZombie(1, 105, 105);

        Entity first = createHuman(2, 120, 105);
        Entity second = createHuman(3, 125, 105);

        ZombieBehaviorSystem behavior =
                new ZombieBehaviorSystem();

        InfectionSystem infection =
                new InfectionSystem();

        behavior.update(
                world,
                List.of(zombie, first, second),
                infection,
                0
        );

        first.addComponent(
                new PositionComponent(500, 500)
        );

        behavior.update(
                world,
                List.of(zombie, first, second),
                infection,
                5
        );

        assertEquals(
                Long.valueOf(3),
                zombie.getComponent(ZombieComponent.class)
                        .orElseThrow()
                        .getTargetId()
        );
    }

    private Entity createHuman(
            long id,
            double x,
            double y
    ) {

        Entity human = new Entity(id);

        human.addComponent(
                new HumanComponent("Test", "Human", 35)
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(x, y)
        );

        human.addComponent(
                new MovementComponent(1.3, id)
        );

        human.addComponent(new NavigationComponent());

        human.addComponent(new ActivityComponent());

        world.addEntity(human);

        return human;
    }

    private Entity createZombie(
            long id,
            double x,
            double y
    ) {

        Entity entity = createHuman(id, x, y);

        entity.getComponent(HealthComponent.class)
                .orElseThrow()
                .damage(100);

        entity.addComponent(
                new ZombieComponent(0)
        );

        entity.addComponent(
                new MovementComponent(0.65, id)
        );

        return entity;
    }

    private MovementComponent movement(Entity entity) {

        return entity.getComponent(
                MovementComponent.class
        ).orElseThrow();
    }

    private ThreatComponent threat(Entity entity) {

        return entity.getComponent(
                ThreatComponent.class
        ).orElseThrow();
    }
}
