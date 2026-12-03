package com.zsim.core.stamina;

import com.zsim.core.combat.CombatUtilityAI;
import com.zsim.core.combat.WeaponType;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.simulation.systems.MovementSystem;
import com.zsim.core.skills.SkillType;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StaminaTest {

    @Test
    void humanStartsWithFullStamina() {

        Entity human = createHuman(50);

        assertEquals(
                100,
                StaminaModel.getOrCreate(human).getStamina(),
                0.001
        );
    }

    @Test
    void runningConsumesStamina() {

        Entity human = createHuman(50);

        StaminaModel.updateMovement(
                human, 30, 30, true
        );

        assertTrue(stamina(human) < 100);
    }

    @Test
    void fitHumanHasBetterEndurance() {

        Entity unfit = createHuman(10);
        Entity fit = createHuman(90);

        StaminaModel.updateMovement(
                unfit, 60, 60, true
        );

        StaminaModel.updateMovement(
                fit, 60, 60, true
        );

        assertTrue(stamina(fit) > stamina(unfit));
    }

    @Test
    void staminaCannotBecomeNegative() {

        StaminaComponent stamina =
                new StaminaComponent();

        stamina.consume(1000);

        assertEquals(0, stamina.getStamina(), 0.001);
    }

    @Test
    void staminaCannotExceedMaximum() {

        StaminaComponent stamina =
                new StaminaComponent();

        stamina.recover(1000);

        assertEquals(
                100,
                stamina.getStamina(),
                0.001
        );
    }

    @Test
    void exhaustionRequiresMeaningfulRecovery() {

        StaminaComponent stamina =
                new StaminaComponent();

        stamina.consume(95);

        assertTrue(stamina.isExhausted());
        assertFalse(stamina.canSprint());

        stamina.recover(20);

        assertTrue(stamina.isExhausted());

        stamina.recover(15);

        assertFalse(stamina.isExhausted());
        assertTrue(stamina.canSprint());
    }

    @Test
    void restingRecoversStamina() {

        Entity human = createHuman(50);

        StaminaModel.getOrCreate(human).consume(80);

        double previous = stamina(human);

        StaminaModel.updateMovement(
                human, 0, 60, false
        );

        assertTrue(stamina(human) > previous);
    }

    @Test
    void sleepingRecoversMoreQuicklyThanResting() {

        Entity resting = createHuman(50);
        Entity sleeping = createHuman(50);

        StaminaModel.getOrCreate(resting).consume(90);
        StaminaModel.getOrCreate(sleeping).consume(90);

        sleeping.getComponent(ActivityComponent.class)
                .orElseThrow()
                .setCurrentActivity(ActivityType.SLEEPING);

        StaminaModel.updateMovement(
                resting, 0, 30, false
        );

        StaminaModel.updateMovement(
                sleeping, 0, 30, false
        );

        assertTrue(
                stamina(sleeping) > stamina(resting)
        );
    }

    @Test
    void exhaustedHumanMovesMoreSlowly() {

        Entity human = createHuman(50);

        double fresh =
                StaminaModel.movementMultiplier(human, true);

        StaminaModel.getOrCreate(human).consume(95);

        double exhausted =
                StaminaModel.movementMultiplier(human, true);

        assertTrue(exhausted < fresh);
    }

    @Test
    void injuriesReducePhysicalCondition() {

        Entity human = createHuman(50);

        double healthy =
                StaminaModel.physicalCondition(human);

        human.getComponent(HealthComponent.class)
                .orElseThrow()
                .damage(60);

        assertTrue(
                StaminaModel.physicalCondition(human)
                        < healthy
        );
    }

    @Test
    void thirstReducesPhysicalCondition() {

        Entity human = createHuman(50);

        double normal =
                StaminaModel.physicalCondition(human);

        human.addComponent(
                new NeedsComponent(0, 90, 0)
        );

        assertTrue(
                StaminaModel.physicalCondition(human)
                        < normal
        );
    }

    @Test
    void meleeCombatConsumesStamina() {

        Entity human = createHuman(50);

        StaminaModel.consumeAttack(
                human, WeaponType.MELEE
        );

        assertTrue(stamina(human) < 100);
    }

    @Test
    void firearmCombatConsumesLessStamina() {

        Entity melee = createHuman(50);
        Entity firearm = createHuman(50);

        StaminaModel.consumeAttack(
                melee, WeaponType.MELEE
        );

        StaminaModel.consumeAttack(
                firearm, WeaponType.FIREARM
        );

        assertTrue(
                stamina(firearm) > stamina(melee)
        );
    }

    @Test
    void exhaustedHumanCannotAttackWithoutEnergy() {

        Entity human = createHuman(50);

        StaminaModel.getOrCreate(human).consume(100);

        assertFalse(
                StaminaModel.canAttack(
                        human, WeaponType.MELEE
                )
        );

        assertFalse(
                StaminaModel.canAttack(
                        human, WeaponType.FIREARM
                )
        );
    }

    @Test
    void exhaustionReducesCombatSuccessChance() {

        Entity human = createHuman(50);

        CombatUtilityAI ai = new CombatUtilityAI();

        double fresh = ai.calculateSuccessChance(
                human, WeaponType.MELEE
        );

        StaminaModel.getOrCreate(human).consume(90);

        double exhausted = ai.calculateSuccessChance(
                human, WeaponType.MELEE
        );

        assertTrue(exhausted < fresh);
    }

    @Test
    void exhaustionDiscouragesFighting() {

        Entity human = createHuman(50);

        CombatUtilityAI ai = new CombatUtilityAI();

        double fresh = ai.evaluate(
                human, WeaponType.MELEE, 1
        ).fight();

        StaminaModel.getOrCreate(human).consume(95);

        double exhausted = ai.evaluate(
                human, WeaponType.MELEE, 1
        ).fight();

        assertTrue(exhausted < fresh);
    }

    @Test
    void stationaryFighterDoesNotRecoverStamina() {

        Entity human = createHuman(50);

        human.getComponent(ActivityComponent.class)
                .orElseThrow()
                .setCurrentActivity(ActivityType.FIGHTING);

        StaminaModel.getOrCreate(human).consume(30);

        double previous = stamina(human);

        StaminaModel.updateMovement(
                human, 0, 10, false
        );

        assertEquals(
                previous,
                stamina(human),
                0.001
        );
    }

    @Test
    void zombieDoesNotCreateStaminaComponent() {

        Entity zombie = createZombie();

        StaminaModel.updateMovement(
                zombie, 60, 60, true
        );

        assertFalse(
                zombie.hasComponent(StaminaComponent.class)
        );
    }

    @Test
    void zombieMovementIsUnaffectedByStamina() {

        Entity zombie = createZombie();

        assertEquals(
                1,
                StaminaModel.movementMultiplier(
                        zombie, true
                ),
                0.001
        );
    }

    @Test
    void deadHumanCannotConsumeStamina() {

        Entity human = createHuman(50);

        StaminaComponent stamina =
                StaminaModel.getOrCreate(human);

        stamina.consume(30);

        human.getComponent(HealthComponent.class)
                .orElseThrow()
                .damage(100);

        StaminaModel.updateMovement(
                human, 0, 60, false
        );

        assertEquals(
                70,
                stamina.getStamina(),
                0.001
        );
    }

    @Test
    void actualFleeingMovementConsumesStamina() {

        Entity human = createHuman(50);

        human.getComponent(ActivityComponent.class)
                .orElseThrow()
                .setCurrentActivity(ActivityType.FLEEING);

        human.getComponent(MovementComponent.class)
                .orElseThrow()
                .setDestination(300, 100);

        new MovementSystem().update(
                List.of(human),
                new TileMap(100, 100, 10),
                1
        );

        assertTrue(stamina(human) < 100);
    }

    @Test
    void stationaryFleeingHumanDoesNotConsumeStamina() {

        Entity human = createHuman(50);

        human.getComponent(ActivityComponent.class)
                .orElseThrow()
                .setCurrentActivity(ActivityType.FLEEING);

        new MovementSystem().update(
                List.of(human),
                new TileMap(100, 100, 10),
                1
        );

        assertEquals(
                100,
                stamina(human),
                0.001
        );
    }

    private Entity createHuman(double fitness) {

        Entity human = new Entity(1);

        human.addComponent(
                new HumanComponent("Test", "Human", 30)
        );

        human.addComponent(new HealthComponent());

        human.addComponent(new ActivityComponent());

        human.addComponent(
                new NeedsComponent(0, 0, 0)
        );

        human.addComponent(
                new PositionComponent(100, 100)
        );

        human.addComponent(
                new MovementComponent(1.3, 12345L)
        );

        human.addComponent(new NavigationComponent());

        SkillComponent skills = new SkillComponent();

        skills.setLevel(SkillType.FITNESS, fitness);
        skills.setLevel(SkillType.COMBAT, 50);

        human.addComponent(skills);

        return human;
    }

    private Entity createZombie() {

        Entity zombie = createHuman(50);

        zombie.getComponent(HealthComponent.class)
                .orElseThrow()
                .damage(100);

        zombie.addComponent(new ZombieComponent(0));

        return zombie;
    }

    private double stamina(Entity human) {

        return StaminaModel.getOrCreate(human)
                .getStamina();
    }
}
