package com.zsim.core.survival;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.simulation.systems.FleeBehaviorSystem;
import com.zsim.core.simulation.systems.ShelterSeekingSystem;
import com.zsim.core.social.HouseholdType;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ShelterSeekingTest {

    @Test
    void shelterObjectivePersists() {

        ShelterSeekingComponent task =
                new ShelterSeekingComponent();

        task.begin(42, 0);

        assertTrue(task.hasTarget());

        assertEquals(
                Long.valueOf(42),
                task.getTargetBuildingId()
        );
    }

    @Test
    void rejectedShelterIsTemporarilyAvoided() {

        ShelterSeekingComponent task =
                new ShelterSeekingComponent();

        task.begin(42, 0);
        task.reject(42, 1800);

        assertFalse(task.hasTarget());

        assertFalse(task.canConsider(42, 600));
        assertTrue(task.canConsider(42, 1800));
    }

    @Test
    void otherSheltersRemainAvailable() {

        ShelterSeekingComponent task =
                new ShelterSeekingComponent();

        task.reject(42, 1800);

        assertTrue(task.canConsider(43, 600));
    }

    @Test
    void emergencyCanCancelShelterObjective() {

        ShelterSeekingComponent task =
                new ShelterSeekingComponent();

        task.begin(42, 0);
        task.clear();

        assertFalse(task.hasTarget());
    }

    @Test
    void onlyVisibleFamilyInsideTheShelterAffectsItsScore() {
        var world = new WorldState("Shelter visibility", 1, new TileMap(20, 20, 10));
        var existingCover = new Entity(1);
        existingCover.addComponent(new BuildingComponent("house", "Existing cover", 20, 10));
        existingCover.addComponent(new PositionComponent(90, 100));
        world.addEntity(existingCover);
        world.addEntity(shelter(2, 110));
        world.addEntity(shelter(3, 98));

        var observer = new Entity(10);
        observer.addComponent(new HumanComponent("Test", "Observer", 35));
        observer.addComponent(new PositionComponent(109, 105));
        observer.addComponent(new HouseholdComponent(1, HouseholdType.FAMILY));
        observer.addComponent(new ResidenceComponent(1));
        observer.addComponent(new MovementComponent(1.3, 1));
        observer.addComponent(new NavigationComponent());
        world.addEntity(observer);

        var hiddenRelative = new Entity(11);
        hiddenRelative.addComponent(new PositionComponent(114, 105));
        hiddenRelative.addComponent(new HouseholdComponent(1, HouseholdType.FAMILY));
        hiddenRelative.addComponent(new HealthComponent());
        world.addEntity(hiddenRelative);

        var visibleRelative = new Entity(12);
        visibleRelative.addComponent(new PositionComponent(108, 105));
        visibleRelative.addComponent(new HouseholdComponent(1, HouseholdType.FAMILY));
        visibleRelative.addComponent(new HealthComponent());
        world.addEntity(visibleRelative);

        var seeking = new ShelterSeekingSystem();
        assertTrue(seeking.update(world, observer, 0));
        ShelterSeekingComponent task = observer.getComponent(ShelterSeekingComponent.class).orElseThrow();
        assertEquals(2L, task.getTargetBuildingId());

        task.clear();
        visibleRelative.addComponent(new PositionComponent(107, 105));
        assertTrue(seeking.update(world, observer, 120));
        assertEquals(3L, task.getTargetBuildingId());
    }

    private static Entity shelter(long id, double x) {
        var building = new Entity(id);
        building.addComponent(new BuildingComponent("house", "Shelter", 10, 10));
        building.addComponent(new PositionComponent(x, 100));
        building.addComponent(new BuildingOccupancyComponent(2, 4));
        building.addComponent(new StructuralIntegrityComponent(100));
        return building;
    }

    @Test
    void refugeExpirationDoesNotInterruptShelterJourney() {

        WorldState world = new WorldState(
                "Shelter Test",
                12345L,
                new TileMap(100, 100, 10)
        );

        Entity human = new Entity(1);

        human.addComponent(
                new HumanComponent("Test", "Human", 35)
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(200, 200)
        );

        human.addComponent(
                new MovementComponent(1.3, 12345L)
        );

        human.addComponent(new NavigationComponent());
        human.addComponent(new ActivityComponent());

        ThreatComponent threat = new ThreatComponent();

        threat.rememberDanger(50, 50, 0);
        threat.beginRefuge(0);

        human.addComponent(threat);

        ShelterSeekingComponent task =
                new ShelterSeekingComponent();

        task.begin(42, 0);

        human.addComponent(task);

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElseThrow();

        movement.setDestination(300, 300);

        world.addEntity(human);

        new FleeBehaviorSystem().update(
                world,
                List.of(human),
                ThreatComponent.REFUGE_DURATION + 60
        );

        assertTrue(task.hasTarget());
        assertTrue(movement.hasDestination());

        assertEquals(
                300,
                movement.getDestinationX(),
                0.001
        );
    }
}
