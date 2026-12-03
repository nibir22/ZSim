package com.zsim.core.combat;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.simulation.systems.CombatSystem;
import com.zsim.core.simulation.systems.ZombieBehaviorSystem;
import com.zsim.core.skills.SkillType;

import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CombatSystemTest {

    @Test
    void zombieHealthCanBeDepleted() {

        ZombieHealthComponent health =
                new ZombieHealthComponent();

        health.damage(45);

        assertEquals(55, health.getHealth());
        assertFalse(health.isDestroyed());

        health.damage(100);

        assertEquals(0, health.getHealth());
        assertTrue(health.isDestroyed());
    }

    @Test
    void armedConfidentHumanPrefersFighting() {

        Entity human = createHuman();

        var decision = new CombatUtilityAI()
                .evaluate(
                        human,
                        WeaponType.FIREARM,
                        1
                );

        assertTrue(decision.shouldFight());
    }

    @Test
    void largeCrowdEncouragesRetreat() {

        Entity human = createHuman();

        var decision = new CombatUtilityAI()
                .evaluate(
                        human,
                        WeaponType.FIREARM,
                        10
                );

        assertFalse(decision.shouldFight());
    }

    @Test
    void weaponsIncreaseFightUtility() {

        Entity human = createHuman();

        CombatUtilityAI ai =
                new CombatUtilityAI();

        double unarmed = ai.evaluate(
                human, WeaponType.UNARMED, 1
        ).fight();

        double armed = ai.evaluate(
                human, WeaponType.FIREARM, 1
        ).fight();

        assertTrue(armed > unarmed);
    }

    @Test
    void lowHealthDiscouragesFighting() {

        Entity human = createHuman();

        CombatUtilityAI ai =
                new CombatUtilityAI();

        double healthy = ai.evaluate(
                human, WeaponType.FIREARM, 1
        ).fight();

        human.getComponent(HealthComponent.class)
                .orElseThrow()
                .damage(80);

        double injured = ai.evaluate(
                human, WeaponType.FIREARM, 1
        ).fight();

        assertTrue(injured < healthy);
    }

    @Test
    void firearmConsumesAmmunition() {

        Entity human = createHuman();
        Entity zombie = createZombie();

        equipFirearm(human, 10);

        CombatSystem system = new CombatSystem();

        system.update(
                List.of(human, zombie),
                new ZombieBehaviorSystem(),
                0
        );

        assertEquals(
                9,
                inventory(human).getAmount(
                        ResourceType.AMMUNITION
                )
        );
    }

    @Test
    void quietPerimeterRestrictsGunfireUntilAZombieGetsClose() {
        var world = new WorldState("Quiet combat", 123, new TileMap(20, 20, 10));
        var home = new Entity(10);
        home.addComponent(new BuildingComponent("house", "Safehouse", 15, 15));
        home.addComponent(new PositionComponent(70, 90));
        world.addEntity(home);

        Entity human = createHuman();
        var faction = new FactionComponent(1, home.getId(), 0, human.getId(),
                FactionComponent.AdmissionRule.CLOSE_TIES);
        faction.addMember(human.getId());
        human.addComponent(faction);
        equipFirearm(human, 10);
        Entity zombie = createZombie();
        world.addEntity(human);
        world.addEntity(zombie);
        var combat = new CombatSystem();
        var zombies = new ZombieBehaviorSystem();

        combat.update(world, List.of(human, zombie), zombies, 0);
        assertEquals(10, inventory(human).getAmount(ResourceType.AMMUNITION));

        zombie.addComponent(new PositionComponent(105, 100));
        combat.update(world, List.of(human, zombie), zombies, 5);
        assertEquals(9, inventory(human).getAmount(ResourceType.AMMUNITION));
    }

    @Test
    void attackCooldownPreventsRepeatedAttacks() {

        Entity human = createHuman();
        Entity zombie = createZombie();

        equipFirearm(human, 10);

        CombatSystem system = new CombatSystem();

        ZombieBehaviorSystem behavior =
                new ZombieBehaviorSystem();

        system.update(
                List.of(human, zombie),
                behavior,
                0
        );

        system.update(
                List.of(human, zombie),
                behavior,
                1
        );

        assertEquals(
                9,
                inventory(human).getAmount(
                        ResourceType.AMMUNITION
                )
        );
    }

    @Test
    void armedHumanCanDestroyZombie() {

        Entity human = createHuman();
        Entity zombie = createZombie();

        equipFirearm(human, 20);

        CombatSystem system = new CombatSystem();

        ZombieBehaviorSystem behavior =
                new ZombieBehaviorSystem();

        for (long time = 0; time < 100; time += 5) {

            system.update(
                    List.of(human, zombie),
                    behavior,
                    time
            );
        }

        assertFalse(
                zombie.getComponent(ZombieComponent.class)
                        .orElseThrow()
                        .isActive()
        );

        assertEquals(
                1,
                human.getComponent(CombatComponent.class)
                        .orElseThrow()
                        .getKills()
        );

        assertFalse(
                zombie.getComponent(MovementComponent.class)
                        .orElseThrow()
                        .hasDestination()
        );
    }

    @Test
    void firearmWithoutAmmunitionCannotAttackAtDistance() {

        Entity human = createHuman();
        Entity zombie = createZombie();

        equipFirearm(human, 0);

        new CombatSystem().update(
                List.of(human, zombie),
                new ZombieBehaviorSystem(),
                0
        );

        assertEquals(
                100,
                zombie.getComponent(
                        ZombieHealthComponent.class
                ).orElseThrow().getHealth()
        );
    }

    @Test
    void destroyedZombieCannotBeAttackedAgain() {

        Entity human = createHuman();
        Entity zombie = createZombie();

        equipFirearm(human, 10);

        zombie.getComponent(ZombieComponent.class)
                .orElseThrow()
                .destroy();

        new CombatSystem().update(
                List.of(human, zombie),
                new ZombieBehaviorSystem(),
                0
        );

        assertEquals(
                10,
                inventory(human).getAmount(
                        ResourceType.AMMUNITION
                )
        );
    }

    private Entity createHuman() {

        Entity human = new Entity(1);

        human.addComponent(
                new HumanComponent("Test", "Human", 35)
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(100, 100)
        );

        human.addComponent(
                new MovementComponent(1.3, 12345L)
        );

        human.addComponent(new NavigationComponent());
        human.addComponent(new ActivityComponent());
        human.addComponent(new NeedsComponent(0, 0, 0));
        human.addComponent(new InventoryComponent());

        PersonalityComponent personality =
                new PersonalityComponent();

        personality.set(
                PersonalityAttribute.COURAGE, 1
        );

        personality.set(
                PersonalityAttribute.AGGRESSION, 1
        );

        personality.set(
                PersonalityAttribute.CAUTIOUSNESS, 0
        );

        human.addComponent(personality);

        SkillComponent skills = new SkillComponent();

        skills.setLevel(SkillType.COMBAT, 100);
        skills.setLevel(SkillType.FITNESS, 100);

        human.addComponent(skills);

        return human;
    }

    private Entity createZombie() {

        Entity zombie = new Entity(2);

        zombie.addComponent(
                new HumanComponent("Test", "Zombie", 35)
        );

        HealthComponent health = new HealthComponent();

        health.damage(100);

        zombie.addComponent(health);

        zombie.addComponent(
                new PositionComponent(110, 100)
        );

        zombie.addComponent(
                new MovementComponent(0.65, 12345L)
        );

        zombie.addComponent(new NavigationComponent());
        zombie.addComponent(new ZombieComponent(0));
        zombie.addComponent(new ZombieHealthComponent());

        return zombie;
    }

    private void equipFirearm(
            Entity human,
            int ammunition
    ) {

        EquipmentComponent equipment =
                new EquipmentComponent();

        equipment.equip(WeaponType.FIREARM);

        human.addComponent(equipment);

        if (ammunition > 0) {

            inventory(human).add(
                    ResourceType.AMMUNITION,
                    ammunition
            );
        }
    }

    private InventoryComponent inventory(Entity human) {

        return human.getComponent(
                InventoryComponent.class
        ).orElseThrow();
    }
}
