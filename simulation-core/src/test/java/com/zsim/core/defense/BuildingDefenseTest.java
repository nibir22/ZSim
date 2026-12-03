package com.zsim.core.defense;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.occupation.OccupationType;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.simulation.systems.InfectionSystem;
import com.zsim.core.simulation.systems.MovementSystem;
import com.zsim.core.simulation.systems.ZombieBehaviorSystem;
import com.zsim.core.skills.SkillType;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.zombie.ZombieState;
import com.zsim.core.zombie.ZombieVariant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BuildingDefenseTest {

    private WorldState world;

    private Entity house;

    private BuildingDefenseSystem defenses;

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Defense Test",
                12345L,
                new TileMap(100, 100, 10)
        );

        defenses = new BuildingDefenseSystem();

        house = new Entity(1);

        house.addComponent(
                new BuildingComponent(
                        "house_small",
                        "Test House",
                        20, 20
                )
        );

        house.addComponent(
                new PositionComponent(100, 100)
        );

        house.addComponent(
                new StructuralIntegrityComponent(100)
        );

        house.addComponent(
                new FortificationComponent(false, false)
        );

        house.addComponent(new InventoryComponent());

        world.addEntity(house);
    }

    @Test
    void improvisedBarricadeHasDurability() {

        fortification().completeConstruction(
                BarricadeLevel.IMPROVISED
        );

        assertTrue(fortification().isBarricaded());

        assertEquals(
                60,
                fortification().getDurability(),
                0.001
        );
    }

    @Test
    void higherLevelsHaveGreaterDurability() {

        for (int i = 1;
             i < BarricadeLevel.values().length;
             i++) {

            assertTrue(
                    BarricadeLevel.values()[i].getDurability()
                    > BarricadeLevel.values()[i - 1]
                            .getDurability()
            );
        }
    }

    @Test
    void unprotectedBuildingAllowsZombieEntry() {

        Entity zombie = createZombie(
                2, ZombieVariant.WALKER
        );

        assertTrue(
                defenses.canEnter(
                        world, zombie,
                        99, 110,
                        101, 110,
                        0
                )
        );
    }

    @Test
    void barricadeBlocksZombieEntry() {

        protect();

        Entity zombie = createZombie(
                2, ZombieVariant.WALKER
        );

        assertFalse(
                defenses.canEnter(
                        world, zombie,
                        99, 110,
                        101, 110,
                        0
                )
        );

        assertEquals(
                55,
                fortification().getDurability(),
                0.001
        );
    }

    @Test
    void alphaCausesMoreBarricadeDamage() {

        protect();

        Entity zombie = createZombie(
                2, ZombieVariant.ALPHA
        );

        defenses.canEnter(
                world, zombie,
                99, 110,
                101, 110,
                0
        );

        assertEquals(
                48,
                fortification().getDurability(),
                0.001
        );
    }

    @Test
    void barricadeAttacksRespectCooldown() {

        protect();

        Entity zombie = createZombie(
                2, ZombieVariant.WALKER
        );

        defenses.canEnter(
                world, zombie,
                99, 110,
                101, 110,
                0
        );

        defenses.canEnter(
                world, zombie,
                99, 110,
                101, 110,
                1
        );

        assertEquals(
                55,
                fortification().getDurability(),
                0.001
        );
    }

    @Test
    void multipleZombiesDamageSameBarricade() {

        protect();

        Entity first = createZombie(
                2, ZombieVariant.WALKER
        );

        Entity second = createZombie(
                3, ZombieVariant.WALKER
        );

        defenses.canEnter(
                world, first,
                99, 110,
                101, 110,
                0
        );

        defenses.canEnter(
                world, second,
                99, 110,
                101, 110,
                0
        );

        assertEquals(
                50,
                fortification().getDurability(),
                0.001
        );
    }

    @Test
    void breachedBarricadeAllowsEntry() {

        protect();

        fortification().damage(60);

        Entity zombie = createZombie(
                2, ZombieVariant.WALKER
        );

        assertTrue(fortification().isBreached());

        assertTrue(
                defenses.canEnter(
                        world, zombie,
                        99, 110,
                        101, 110,
                        0
                )
        );
    }

    @Test
    void nonresidentCannotEnterProtectedBuilding() {

        protect();

        Entity human = createHuman(2);
        human.getComponent(ResidenceComponent.class).orElseThrow()
                .changeResidence(null, 0, "Test visitor");

        human.addComponent(
                new PositionComponent(99, 110)
        );

        assertFalse(
                defenses.canEnter(
                        world, human,
                        99, 110,
                        101, 110,
                        0
                )
        );

        assertEquals(
                60,
                fortification().getDurability(),
                0.001
        );
    }

    @Test
    void zombieMovementCannotCrossActiveBarricade() {

        protect();

        Entity zombie = createZombie(
                2, ZombieVariant.ALPHA
        );

        zombie.getComponent(ZombieComponent.class)
                .orElseThrow()
                .setState(ZombieState.PURSUING);

        zombie.getComponent(MovementComponent.class)
                .orElseThrow()
                .setDestination(110, 110);

        new MovementSystem().update(
                world,
                List.of(zombie),
                1,
                0
        );

        assertTrue(
                zombie.getComponent(PositionComponent.class)
                        .orElseThrow()
                        .x() < 100
        );
    }

    @Test
    void survivorCanConstructImprovisedBarricade() {

        Entity human = createHuman(2);

        for (long time = 0; time < 300; time++) {

            defenses.updateConstruction(
                    world, List.of(human), time
            );
        }

        assertEquals(
                BarricadeLevel.IMPROVISED,
                fortification().getLevel()
        );

        assertFalse(
                fortification().hasImprovisedMaterials()
        );
    }

    @Test
    void insufficientMaterialsPreventUpgrade() {

        protect();

        Entity human = createHuman(2);

        for (long time = 0; time < 1000; time++) {

            defenses.updateConstruction(
                    world, List.of(human), time
            );
        }

        assertEquals(
                BarricadeLevel.IMPROVISED,
                fortification().getLevel()
        );
    }

    @Test
    void upgradeConsumesWoodButNotTools() {

        protect();

        Entity human = createHuman(2);

        InventoryComponent inventory = house
                .getComponent(InventoryComponent.class)
                .orElseThrow();

        inventory.add(ResourceType.WOOD, 4);
        inventory.add(ResourceType.TOOLS, 1);

        for (long time = 0; time < 1000; time++) {

            defenses.updateConstruction(
                    world, List.of(human), time
            );
        }

        assertEquals(
                BarricadeLevel.REINFORCED,
                fortification().getLevel()
        );

        assertEquals(
                0,
                inventory.getAmount(ResourceType.WOOD)
        );

        assertEquals(
                1,
                inventory.getAmount(ResourceType.TOOLS)
        );
    }

    @Test
    void civilianDoesNotAutomaticallyBuildDefenses() {

        Entity human = createHuman(2);

        human.removeComponent(
                OutbreakAwarenessComponent.class
        );

        defenses.updateConstruction(
                world, List.of(human), 0
        );

        assertFalse(
                fortification().isBarricaded()
        );

        assertFalse(
                human.hasComponent(
                        ConstructionComponent.class
                )
        );
    }

    @Test
    void zombieInsidePreventsConstruction() {

        Entity human = createHuman(2);

        Entity zombie = createZombie(
                3, ZombieVariant.WALKER
        );

        zombie.addComponent(
                new PositionComponent(112, 110)
        );

        defenses.updateConstruction(
                world, List.of(human, zombie), 0
        );

        assertFalse(
                human.hasComponent(
                        ConstructionComponent.class
                )
        );
    }

    @Test
    void ambientRoutePastABarricadeDoesNotStartASiege() {
        protect();
        Entity zombie = createZombie(2, ZombieVariant.WALKER);
        zombie.getComponent(ZombieComponent.class).orElseThrow().setState(ZombieState.WANDERING);
        MovementComponent movement = zombie.getComponent(MovementComponent.class).orElseThrow();
        movement.setDestination(140, 110);

        assertFalse(defenses.canEnter(world, zombie, 99, 110, 101, 110, 0));
        assertEquals(60, fortification().getDurability());
        assertFalse(movement.hasDestination());
    }

    @Test
    void wanderingZombieCanDamageBarricade() {

        protect();

        Entity zombie = createZombie(
                2, ZombieVariant.WALKER
        );

        zombie.getComponent(ZombieComponent.class)
                .orElseThrow()
                .setState(ZombieState.WANDERING);

        assertFalse(
                defenses.canEnter(
                        world, zombie,
                        99, 110,
                        101, 110,
                        0
                )
        );

        assertEquals(
                55,
                fortification().getDurability(),
                0.001
        );
    }

    @Test
    void wanderingZombieCanAttemptToEscapeBarricade() {

        protect();

        Entity zombie = createZombie(
                2, ZombieVariant.WALKER
        );

        zombie.addComponent(
                new PositionComponent(119, 110)
        );

        zombie.getComponent(ZombieComponent.class)
                .orElseThrow()
                .setState(ZombieState.WANDERING);

        assertFalse(
                defenses.canEnter(
                        world, zombie,
                        119, 110,
                        121, 110,
                        0
                )
        );

        assertEquals(
                55,
                fortification().getDurability(),
                0.001
        );
    }

    @Test
    void wallsMuffleRunningButShoutingCarriesOutside() {
        Entity zombie = createZombie(2, ZombieVariant.WALKER);
        zombie.addComponent(new PositionComponent(80, 110));
        var behavior = new ZombieBehaviorSystem();
        var infection = new InfectionSystem();
        var people = List.of(zombie);

        behavior.emitSound(new com.zsim.core.sound.SoundEvent(
                3, com.zsim.core.sound.SoundType.RUNNING, 110, 110, 0, 10));
        behavior.update(world, people, infection, 1);
        ZombieComponent state = zombie.getComponent(ZombieComponent.class).orElseThrow();
        assertNotEquals(ZombieState.INVESTIGATING, state.getState());

        behavior.emitSound(new com.zsim.core.sound.SoundEvent(
                3, com.zsim.core.sound.SoundType.SHOUTING, 110, 110, 0, 10));
        behavior.update(world, people, infection, 2);
        assertEquals(ZombieState.INVESTIGATING, state.getState());
    }

    @Test
    void noiseInsideBarricadedHouseAttractsZombie() {

        protect();

        Entity zombie = createZombie(
                2, ZombieVariant.ALPHA
        );

        var behavior =
                new com.zsim.core.simulation.systems
                        .ZombieBehaviorSystem();

        var infection =
                new com.zsim.core.simulation.systems
                        .InfectionSystem();

        behavior.emitSound(
                new com.zsim.core.sound.SoundEvent(
                        100,
                        com.zsim.core.sound.SoundType.SHOUTING,
                        110, 110,
                        0, 30
                )
        );

        behavior.update(
                world,
                List.of(zombie),
                infection,
                0
        );

        assertEquals(
                ZombieState.INVESTIGATING,
                zombie.getComponent(ZombieComponent.class)
                        .orElseThrow()
                        .getState()
        );

        assertTrue(
                zombie.getComponent(MovementComponent.class)
                        .orElseThrow()
                        .hasDestination()
        );

        MovementSystem movement = new MovementSystem();

        for (long time = 0; time < 5; time++) {

            movement.update(
                    world,
                    List.of(zombie),
                    1,
                    time
            );
        }

        assertTrue(
                fortification().getDurability() < 60
        );
    }

    @Test
    void survivorCannotEscapeInternalOutbreak() {

        protect();

        Entity human = createHuman(2);

        human.addComponent(
                new PositionComponent(119, 110)
        );

        human.getComponent(MovementComponent.class)
                .orElseThrow()
                .setDestination(150, 110);

        Entity zombie = createZombie(
                3, ZombieVariant.WALKER
        );

        zombie.addComponent(
                new PositionComponent(110, 110)
        );

        for (long time = 0; time < 120; time++) {

            assertFalse(
                    defenses.canEnter(
                            world, human,
                            119, 110,
                            121, 110,
                            time
                    )
            );
        }

        assertEquals(
                60,
                fortification().getDurability(),
                0.001
        );
    }

    @Test
    void survivorCanEscapeAfterBarricadeBreach() {

        protect();

        Entity human = createHuman(2);

        fortification().damage(60);

        assertTrue(
                defenses.canEnter(
                        world, human,
                        119, 110,
                        121, 110,
                        0
                )
        );
    }

    @Test
    void residentCanEnterAndLeaveWithoutDamagingBarricade() {

        protect();
        Entity resident = createHuman(2);

        assertTrue(defenses.canEnter(world, resident, 121, 110, 119, 110, 0));
        assertTrue(defenses.canEnter(world, resident, 119, 110, 121, 110, 0));
        assertEquals(60, fortification().getDurability(), 0.001);
    }

    @Test
    void staffedPerimeterAdmitsEmployeesAndContainsAnIndoorZombie() {
        fortification().establishStaffedPerimeter(BarricadeLevel.REINFORCED);
        Entity employee = createHuman(2);
        employee.removeComponent(ResidenceComponent.class);
        employee.addComponent(new OccupationComponent(OccupationType.WAREHOUSE_WORKER, 1L));

        assertTrue(defenses.canEnter(world, employee, 99, 110, 101, 110, 0));
        assertTrue(defenses.canEnter(world, employee, 101, 110, 99, 110, 0));
        assertEquals(180, fortification().getDurability());

        Entity zombie = createZombie(3, ZombieVariant.WALKER);
        zombie.addComponent(new PositionComponent(110, 110));
        assertFalse(defenses.canEnter(world, employee, 99, 110, 101, 110, 1));
        assertFalse(defenses.canEnter(world, employee, 101, 110, 99, 110, 1));
        assertEquals(180, fortification().getDurability());
    }

    @Test
    void scavengerKeepsTheRouteWhileBreachingAStaffedPerimeter() {
        fortification().establishStaffedPerimeter(BarricadeLevel.IMPROVISED);
        Entity scavenger = createHuman(2);
        scavenger.removeComponent(ResidenceComponent.class);
        scavenger.addComponent(new PositionComponent(99, 110));
        assertFalse(defenses.canEnter(world, scavenger, 99, 110, 101, 110, 0));
        assertEquals(60, fortification().getDurability());

        var task = new ScavengingComponent();
        task.begin(house.getId(), ResourceType.FOOD);
        scavenger.addComponent(task);
        scavenger.getComponent(MovementComponent.class).orElseThrow().setDestination(110, 110);

        var movement = new MovementSystem();
        for (long time = 1; time <= 100; time++) {
            movement.update(world, List.of(scavenger), 1, time);
        }

        assertTrue(fortification().isBreached());
        assertTrue(scavenger.getComponent(PositionComponent.class).orElseThrow().x() >= 100);
    }

    @Test
    void trappedAlphaCanDestroyBarricade() {

        protect();

        Entity zombie = createZombie(
                2, ZombieVariant.ALPHA
        );

        zombie.addComponent(
                new PositionComponent(119, 110)
        );

        for (long time = 0; time <= 40; time += 10) {

            defenses.canEnter(
                    world, zombie,
                    119, 110,
                    121, 110,
                    time
            );
        }

        assertTrue(fortification().isBreached());

        assertTrue(
                defenses.canEnter(
                        world, zombie,
                        119, 110,
                        121, 110,
                        41
                )
        );
    }

    @Test
    void idleIndoorZombieLeavesUnbarricadedBuilding() {

        Entity zombie = createZombie(2, ZombieVariant.WALKER);
        zombie.addComponent(new PositionComponent(119, 110));
        List<Entity> agents = List.of(zombie);

        new ZombieBehaviorSystem().update(
                world, agents, new InfectionSystem(), 1
        );
        new MovementSystem().update(world, agents, 5, 1);

        assertTrue(zombie.getComponent(PositionComponent.class)
                .orElseThrow().x() >= 120);
    }

    @Test
    void idleIndoorZombieBreachesBarricadeBeforeLeaving() {

        protect();
        Entity zombie = createZombie(2, ZombieVariant.ALPHA);
        zombie.addComponent(new PositionComponent(119, 110));
        List<Entity> agents = List.of(zombie);

        ZombieBehaviorSystem behavior = new ZombieBehaviorSystem();
        InfectionSystem infection = new InfectionSystem();
        MovementSystem movement = new MovementSystem();

        behavior.update(world, agents, infection, 1);
        movement.update(world, agents, 1, 1);

        assertTrue(zombie.getComponent(PositionComponent.class)
                .orElseThrow().x() < 120);
        assertTrue(fortification().isBarricaded());
        assertTrue(fortification().getDurability()
                < fortification().getMaximumDurability());

        for (long time = 2; time <= 60; time++) {
            behavior.update(world, agents, infection, time);
            movement.update(world, agents, 1, time);
        }

        assertTrue(fortification().isBreached());
        assertTrue(zombie.getComponent(PositionComponent.class)
                .orElseThrow().x() >= 120);
    }

    private void protect() {

        fortification().completeConstruction(
                BarricadeLevel.IMPROVISED
        );
    }

    private FortificationComponent fortification() {

        return house.getComponent(
                FortificationComponent.class
        ).orElseThrow();
    }

    private Entity createHuman(long id) {

        Entity human = new Entity(id);

        human.addComponent(
                new HumanComponent("Test", "Human", 30)
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(110, 110)
        );

        human.addComponent(
                new MovementComponent(1.3, id)
        );

        human.addComponent(new NavigationComponent());

        human.addComponent(new ActivityComponent());

        human.getComponent(ActivityComponent.class)
                .orElseThrow()
                .setCurrentActivity(
                        ActivityType.RECREATION
                );

        human.addComponent(
                new NeedsComponent(0, 0, 0)
        );

        human.addComponent(
                new ResidenceComponent(1)
        );

        human.addComponent(
                new OutbreakAwarenessComponent(
                        0, "Test"
                )
        );

        human.addComponent(new InventoryComponent());

        SkillComponent skills = new SkillComponent();

        skills.setLevel(SkillType.CONSTRUCTION, 100);
        skills.setLevel(SkillType.FITNESS, 100);

        human.addComponent(skills);

        world.addEntity(human);

        return human;
    }

    private Entity createZombie(
            long id,
            ZombieVariant variant
    ) {

        Entity zombie = new Entity(id);

        zombie.addComponent(
                new HumanComponent("Test", "Zombie", 30)
        );

        HealthComponent health = new HealthComponent();

        health.damage(100);

        zombie.addComponent(health);

        zombie.addComponent(
                new PositionComponent(99, 110)
        );

        zombie.addComponent(
                new MovementComponent(3, id)
        );

        zombie.addComponent(new NavigationComponent());

        zombie.addComponent(new ZombieComponent(0));

        zombie.addComponent(
                new ZombieVariantComponent(variant)
        );

        world.addEntity(zombie);

        return zombie;
    }
}
