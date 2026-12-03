package com.zsim.core.perception;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.simulation.SimulationEngine;
import com.zsim.core.simulation.systems.*;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.zombie.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CivilianRecognitionTest {

    private WorldState world;

    private CivilianPerceptionSystem perception;

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Civilian Recognition Test",
                12345L,
                new TileMap(100, 100, 10)
        );

        perception = new CivilianPerceptionSystem();
    }

    @Test
    void patientZeroIsAlpha() {

        assertEquals(
                ZombieVariant.ALPHA,
                ZombieVariantSelector.select(
                        true, new Random(123)
                )
        );
    }

    @Test
    void alphaHasStrongerAttributes() {

        ZombieVariant alpha = ZombieVariant.ALPHA;
        ZombieVariant walker = ZombieVariant.WALKER;

        assertTrue(
                alpha.getHealth() > walker.getHealth()
        );

        assertTrue(
                alpha.getAttackDamage()
                        > walker.getAttackDamage()
        );

        assertTrue(
                alpha.getAttackCooldown()
                        < walker.getAttackCooldown()
        );

        assertTrue(
                alpha.getMinimumSpeed()
                        > walker.getMaximumSpeed()
        );
    }

    @Test
    void alphaSurvivesDamageThatDestroysWalker() {

        ZombieHealthComponent walker =
                new ZombieHealthComponent(
                        ZombieVariant.WALKER.getHealth()
                );

        ZombieHealthComponent alpha =
                new ZombieHealthComponent(
                        ZombieVariant.ALPHA.getHealth()
                );

        walker.damage(100);
        alpha.damage(100);

        assertTrue(walker.isDestroyed());
        assertFalse(alpha.isDestroyed());
    }

    @Test
    void patientZeroReanimatesWithAlphaHealth() {

        Entity human = createHuman(1, 100, 100);

        HealthComponent health = human
                .getComponent(HealthComponent.class)
                .orElseThrow();

        health.setInfected(true);
        health.damage(100);

        human.addComponent(
                new InfectionComponent(
                        0, 100, 200, null
                )
        );

        human.addComponent(
                new DeathComponent(200, "Infection")
        );

        new ReanimationSystem().update(
                world, List.of(human), 1000
        );

        assertEquals(
                ZombieVariant.ALPHA,
                human.getComponent(
                        ZombieVariantComponent.class
                ).orElseThrow().variant()
        );

        assertEquals(
                250,
                human.getComponent(
                        ZombieHealthComponent.class
                ).orElseThrow().getHealth(),
                0.001
        );
    }

    @Test
    void seeingPassiveZombieDoesNotConfirmOutbreak() {

        Entity human = createHuman(1, 100, 100);

        Entity zombie = createZombie(2, 110, 100);

        for (long time = 0; time < 300; time += 5) {

            perception.update(
                    world,
                    List.of(human, zombie),
                    time
            );
        }

        assertFalse(isAware(human));

        assertTrue(
                human.getComponent(
                        CivilianSuspicionComponent.class
                ).orElseThrow().getSuspicion() > 0
        );
    }

    @Test
    void witnessingAttackConfirmsThreat() {

        Entity observer = createHuman(1, 100, 100);

        Entity victim = createHuman(2, 110, 100);

        Entity zombie = createZombie(3, 111, 100);

        zombie.addComponent(
                new AttackEvidenceComponent(
                        victim.getId(),
                        111, 100,
                        110, 100,
                        10
                )
        );

        perception.update(
                world,
                List.of(observer, victim, zombie),
                10
        );

        assertTrue(isAware(observer));
        assertTrue(isAware(victim));
    }

    @Test
    void personalAttackConfirmsThreatEvenWithoutInfection() {

        Entity human = createHuman(1, 100, 100);

        Entity zombie = createZombie(2, 101, 100);

        zombie.addComponent(
                new AttackEvidenceComponent(
                        human.getId(),
                        101, 100,
                        100, 100,
                        10
                )
        );

        perception.update(
                world,
                List.of(human, zombie),
                10
        );

        assertTrue(isAware(human));

        assertFalse(
                human.getComponent(HealthComponent.class)
                        .orElseThrow().isInfected()
        );
    }

    @Test
    void attackInsideAnotherHouseIsNotWitnessed() {

        addBuilding(10, 100, 100);
        addBuilding(11, 120, 100);

        Entity observer = createHuman(1, 105, 105);

        Entity victim = createHuman(2, 125, 105);

        Entity zombie = createZombie(3, 126, 105);

        zombie.addComponent(
                new AttackEvidenceComponent(
                        victim.getId(),
                        126, 105,
                        125, 105,
                        10
                )
        );

        perception.update(
                world,
                List.of(observer, victim, zombie),
                10
        );

        assertFalse(isAware(observer));
        assertTrue(isAware(victim));
    }

    @Test
    void sustainedVisiblePursuitCanConfirmThreat() {

        Entity human = createHuman(1, 100, 100);

        Entity zombie = createZombie(2, 110, 100);

        ZombieComponent behavior = zombie
                .getComponent(ZombieComponent.class)
                .orElseThrow();

        behavior.setState(ZombieState.PURSUING);
        behavior.setTargetId(human.getId());

        for (long time = 0; time < 60; time += 5) {

            perception.update(
                    world,
                    List.of(human, zombie),
                    time
            );
        }

        assertTrue(isAware(human));
    }

    @Test
    void awarenessDoesNotExpireAfterLosingSight() {

        Entity human = createHuman(1, 100, 100);

        Entity zombie = createZombie(2, 101, 100);

        zombie.addComponent(
                new AttackEvidenceComponent(
                        human.getId(),
                        101, 100,
                        100, 100,
                        10
                )
        );

        perception.update(
                world,
                List.of(human, zombie),
                10
        );

        perception.update(
                world,
                List.of(human),
                86400
        );

        assertTrue(isAware(human));
    }

    @Test
    void civilianDoesNotImmediatelyEnterCombat() {

        Entity human = createHuman(1, 100, 100);

        createZombie(2, 115, 100);

        SimulationEngine engine =
                new SimulationEngine(world, 0);

        engine.setPaused(false);
        engine.update(0.02);

        assertFalse(isAware(human));

        assertFalse(
                human.getComponent(CombatComponent.class)
                        .map(CombatComponent::isFighting)
                        .orElse(false)
        );
    }

    private boolean isAware(Entity human) {

        return human.hasComponent(
                OutbreakAwarenessComponent.class
        );
    }

    private Entity createHuman(
            long id,
            double x,
            double y
    ) {

        Entity human = new Entity(id);

        human.addComponent(
                new HumanComponent(
                        "Test", "Human", 35
                )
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
        human.addComponent(new InventoryComponent());

        world.addEntity(human);

        return human;
    }

    private Entity createZombie(
            long id,
            double x,
            double y
    ) {

        Entity zombie = createHuman(id, x, y);

        zombie.getComponent(HealthComponent.class)
                .orElseThrow().damage(100);

        zombie.addComponent(new ZombieComponent(0));
        zombie.addComponent(new ZombieHealthComponent());

        zombie.addComponent(
                new ZombieVariantComponent(
                        ZombieVariant.WALKER
                )
        );

        return zombie;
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
                        10, 10
                )
        );

        world.addEntity(building);
    }
}
