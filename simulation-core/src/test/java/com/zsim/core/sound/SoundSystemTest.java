package com.zsim.core.sound;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.simulation.systems.*;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.zombie.ZombieState;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SoundSystemTest {

    @Test
    void soundWeakensWithDistance() {

        SoundEvent sound = new SoundEvent(
                1, SoundType.RUNNING,
                100, 100, 0, 10
        );

        assertTrue(
                sound.strengthAt(110, 100)
                > sound.strengthAt(130, 100)
        );
    }

    @Test
    void soundOutsideRadiusCannotBeHeard() {

        SoundEvent sound = new SoundEvent(
                1, SoundType.FOOTSTEPS,
                100, 100, 0, 10
        );

        SoundField field = new SoundField();

        field.add(sound);

        assertNull(
                field.findStrongest(150, 100, 5)
        );
    }

    @Test
    void expiredSoundCannotBeHeard() {

        SoundField field = new SoundField();

        field.add(
                new SoundEvent(
                        1, SoundType.RUNNING,
                        100, 100, 0, 10
                )
        );

        assertNotNull(
                field.findStrongest(110, 100, 5)
        );

        assertNull(
                field.findStrongest(110, 100, 10)
        );
    }

    @Test
    void strongestSoundIsSelected() {

        SoundField field = new SoundField();

        SoundEvent footsteps = new SoundEvent(
                1, SoundType.FOOTSTEPS,
                105, 100, 0, 10
        );

        SoundEvent gunfire = new SoundEvent(
                2, SoundType.GUNFIRE,
                200, 100, 0, 10
        );

        field.add(footsteps);
        field.add(gunfire);

        assertEquals(
                gunfire,
                field.findStrongest(100, 100, 5)
        );
    }

    @Test
    void localSoundCrossesSpatialCellBoundary() {

        SoundField field = new SoundField();

        SoundEvent sound = new SoundEvent(
                1, SoundType.RUNNING,
                81, 100, 0, 10
        );

        field.add(sound);

        assertEquals(
                sound,
                field.findStrongest(79, 100, 5)
        );
    }

    @Test
    void zombieInvestigatesRunningHumanBeyondVision() {

        WorldState world = createWorld();

        Entity zombie = createZombie(1, 105, 105);

        Entity human = createHuman(2, 135, 105);

        human.getComponent(ActivityComponent.class)
                .orElseThrow()
                .setCurrentActivity(
                        ActivityType.FLEEING
                );

        movement(human).setDestination(200, 105);

        world.addEntity(zombie);
        world.addEntity(human);

        new ZombieBehaviorSystem().update(
                world,
                List.of(zombie, human),
                new InfectionSystem(),
                0
        );

        assertEquals(
                ZombieState.INVESTIGATING,
                zombieState(zombie).getState()
        );

        assertTrue(
                movement(zombie).hasDestination()
        );

        assertEquals(
                135,
                movement(zombie).getDestinationX(),
                0.001
        );

        assertNull(
                zombieState(zombie).getTargetId()
        );
    }

    @Test
    void zombieRemainsDormantWithoutStimuli() {

        WorldState world = createWorld();

        Entity zombie = createZombie(1, 105, 105);

        world.addEntity(zombie);

        new ZombieBehaviorSystem().update(
                world,
                List.of(zombie),
                new InfectionSystem(),
                600
        );

        assertEquals(
                ZombieState.DORMANT,
                zombieState(zombie).getState()
        );

        assertFalse(
                movement(zombie).hasDestination()
        );
    }

    @Test
    void zombieContinuesTowardsLastHeardLocation() {

        WorldState world = createWorld();

        Entity zombie = createZombie(1, 105, 105);

        world.addEntity(zombie);

        ZombieBehaviorSystem behavior =
                new ZombieBehaviorSystem();

        InfectionSystem infection =
                new InfectionSystem();

        behavior.emitSound(
                new SoundEvent(
                        99,
                        SoundType.GUNFIRE,
                        300, 105,
                        0, 10
                )
        );

        behavior.update(
                world,
                List.of(zombie),
                infection,
                0
        );

        assertTrue(
                movement(zombie).hasDestination()
        );

        behavior.update(
                world,
                List.of(zombie),
                infection,
                20
        );

        assertEquals(
                ZombieState.INVESTIGATING,
                zombieState(zombie).getState()
        );

        assertEquals(
                300,
                movement(zombie).getDestinationX(),
                0.001
        );
    }

    @Test
    void zombieSearchesAfterReachingSoundLocation() {

        WorldState world = createWorld();

        Entity zombie = createZombie(1, 105, 105);

        world.addEntity(zombie);

        ZombieBehaviorSystem behavior =
                new ZombieBehaviorSystem();

        InfectionSystem infection =
                new InfectionSystem();

        behavior.emitSound(
                new SoundEvent(
                        99,
                        SoundType.GUNFIRE,
                        300, 105,
                        0, 10
                )
        );

        behavior.update(
                world, List.of(zombie), infection, 0
        );

        zombie.addComponent(
                new PositionComponent(300, 105)
        );

        movement(zombie).clearDestination();

        behavior.update(
                world, List.of(zombie), infection, 20
        );

        assertEquals(
                ZombieState.SEARCHING,
                zombieState(zombie).getState()
        );
    }

    private WorldState createWorld() {

        return new WorldState(
                "Sound Test",
                12345L,
                new TileMap(100, 100, 10)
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

        return human;
    }

    private Entity createZombie(
            long id,
            double x,
            double y
    ) {

        Entity zombie = createHuman(id, x, y);

        zombie.getComponent(HealthComponent.class)
                .orElseThrow()
                .damage(100);

        zombie.addComponent(
                new ZombieComponent(0)
        );

        zombie.addComponent(
                new MovementComponent(0.65, id)
        );

        return zombie;
    }

    private MovementComponent movement(Entity entity) {

        return entity.getComponent(
                MovementComponent.class
        ).orElseThrow();
    }

    private ZombieComponent zombieState(Entity entity) {

        return entity.getComponent(
                ZombieComponent.class
        ).orElseThrow();
    }
}
