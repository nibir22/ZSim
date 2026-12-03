package com.zsim.core.zombie;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.simulation.systems.InfectionSystem;
import com.zsim.core.simulation.systems.ZombieBehaviorSystem;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ZombiePersistenceTest {

    private WorldState world;

    private Entity zombie;
    private Entity human;

    private ZombieBehaviorSystem behavior;
    private InfectionSystem infection;

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Zombie Persistence Test",
                12345L,
                new TileMap(100, 100, 10)
        );

        behavior = new ZombieBehaviorSystem();
        infection = new InfectionSystem();

        zombie = createHuman(1, 100, 100, 0.65);

        zombie.getComponent(HealthComponent.class)
                .orElseThrow()
                .damage(100);

        zombie.addComponent(new ZombieComponent(0));

        zombie.addComponent(
                new ZombieVariantComponent(
                        ZombieVariant.WALKER
                )
        );

        zombie.addComponent(
                new ZombieHealthComponent(100)
        );

        human = createHuman(2, 110, 100, 1.3);
    }

    @Test
    void walkerTracksMovingTargetEverySecond() {

        update(0);

        human.addComponent(
                new PositionComponent(115, 100)
        );

        update(1);

        assertEquals(
                115,
                movement().getDestinationX(),
                0.001
        );

        assertEquals(
                ZombieState.PURSUING,
                state().getState()
        );
    }

    @Test
    void alphaTracksMovingTargetEverySecond() {

        zombie.addComponent(
                new ZombieVariantComponent(
                        ZombieVariant.ALPHA
                )
        );

        update(0);

        human.addComponent(
                new PositionComponent(115, 100)
        );

        update(1);

        assertEquals(
                115,
                movement().getDestinationX(),
                0.001
        );
    }

    @Test
    void zombieRemembersLastVisiblePosition() {

        update(0);

        human.addComponent(
                new PositionComponent(200, 200)
        );

        update(1);

        assertNull(state().getTargetId());

        assertEquals(
                ZombieState.INVESTIGATING,
                state().getState()
        );

        assertEquals(
                110,
                movement().getDestinationX(),
                0.001
        );

        assertEquals(
                100,
                movement().getDestinationY(),
                0.001
        );
    }

    @Test
    void zombieDoesNotTrackHiddenSurvivor() {

        addBuilding(100, 120, 90);

        update(0);

        human.addComponent(
                new PositionComponent(125, 100)
        );

        update(1);

        assertNull(state().getTargetId());

        assertEquals(
                110,
                memory().getLastKnownX(),
                0.001
        );

        assertEquals(
                110,
                movement().getDestinationX(),
                0.001
        );
    }

    @Test
    void reachingLastKnownLocationStartsSearch() {

        update(0);

        human.addComponent(
                new PositionComponent(200, 200)
        );

        update(1);

        zombie.addComponent(
                new PositionComponent(110, 100)
        );

        update(2);

        assertEquals(
                ZombieState.SEARCHING,
                state().getState()
        );

        assertTrue(memory().isSearching(2));

        assertTrue(
                memory().getSearchAttempts() > 0
        );
    }

    @Test
    void expiredMemoryDoesNotTrackSurvivorForever() {

        update(0);

        human.addComponent(
                new PositionComponent(200, 200)
        );

        update(
                ZombieBehaviorConfig.MEMORY_DURATION + 1
        );

        assertFalse(memory().hasMemory());

        assertNull(state().getTargetId());

        assertEquals(
                ZombieState.DORMANT,
                state().getState()
        );
    }

    @Test
    void visibleSurvivorInterruptsSearching() {

        update(0);

        human.addComponent(
                new PositionComponent(200, 200)
        );

        update(1);

        zombie.addComponent(
                new PositionComponent(110, 100)
        );

        update(2);

        assertEquals(
                ZombieState.SEARCHING,
                state().getState()
        );

        human.addComponent(
                new PositionComponent(115, 100)
        );

        update(3);

        assertEquals(
                ZombieState.PURSUING,
                state().getState()
        );

        assertEquals(
                Long.valueOf(human.getId()),
                state().getTargetId()
        );
    }

    @Test
    void dormantZombieEventuallyWanders() {

        human.addComponent(
                new PositionComponent(800, 800)
        );

        state().setNextDecisionTime(0);

        boolean wandered = false;

        for (long time = 0; time < 10000; time++) {

            update(time);

            if (state().getState()
                    == ZombieState.WANDERING) {

                wandered = true;

                break;
            }
        }

        assertTrue(wandered);

        assertTrue(movement().hasDestination());
    }

    @Test
    void destroyedZombieCannotResumePursuit() {

        state().destroy();

        update(0);

        assertEquals(
                ZombieState.DESTROYED,
                state().getState()
        );

        assertFalse(movement().hasDestination());
    }

    private void update(long time) {

        behavior.update(
                world,
                List.of(zombie, human),
                infection,
                time
        );
    }

    private ZombieComponent state() {

        return zombie.getComponent(
                ZombieComponent.class
        ).orElseThrow();
    }

    private ZombieMemoryComponent memory() {

        return zombie.getComponent(
                ZombieMemoryComponent.class
        ).orElseThrow();
    }

    private MovementComponent movement() {

        return zombie.getComponent(
                MovementComponent.class
        ).orElseThrow();
    }

    private Entity createHuman(
            long id,
            double x,
            double y,
            double speed
    ) {

        Entity entity = new Entity(id);

        entity.addComponent(
                new HumanComponent("Test", "Human", 35)
        );

        entity.addComponent(new HealthComponent());

        entity.addComponent(
                new PositionComponent(x, y)
        );

        entity.addComponent(
                new MovementComponent(speed, id)
        );

        entity.addComponent(new NavigationComponent());
        entity.addComponent(new ActivityComponent());

        world.addEntity(entity);

        return entity;
    }

    private void addBuilding(
            long id,
            double x,
            double y
    ) {

        Entity building = new Entity(id);

        building.addComponent(
                new PositionComponent(x, y)
        );

        building.addComponent(
                new BuildingComponent(
                        "house_small",
                        "Test House",
                        10,
                        20
                )
        );

        world.addEntity(building);
    }
}
