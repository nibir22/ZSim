package com.zsim.core.simulation;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.social.RelationshipType;
import com.zsim.core.social.TrustModel;
import com.zsim.core.skills.SkillType;
import com.zsim.core.simulation.systems.*;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SurvivorBehaviorTest {

    private WorldState world;
    private Entity human;

    private final OutbreakAwarenessSystem awareness =
            new OutbreakAwarenessSystem();

    private final SurvivorBehaviorSystem survivors =
            new SurvivorBehaviorSystem();

    @BeforeEach
    void setup() {

        world = new WorldState(
                "Survivor Test",
                12345L,
                new TileMap(100, 100, 10)
        );

        Entity home = new Entity(1);

        home.addComponent(
                new BuildingComponent(
                        "house",
                        "Test House",
                        12,
                        10
                )
        );

        home.addComponent(
                new PositionComponent(100, 100)
        );

        home.addComponent(
                new StructuralIntegrityComponent(100)
        );

        world.addEntity(home);

        human = new Entity(100);

        human.addComponent(
                new HumanComponent(
                        "Test", "Human", 35
                )
        );

        human.addComponent(new HealthComponent());

        human.addComponent(
                new PositionComponent(105, 105)
        );

        human.addComponent(
                new ResidenceComponent(1)
        );

        human.addComponent(
                new NeedsComponent(0, 0, 0)
        );

        human.addComponent(
                new MovementComponent(1.3, 12345L)
        );

        human.addComponent(new NavigationComponent());
        human.addComponent(new ActivityComponent());

        human.addComponent(
                new ScheduleComponent(
                        1320, 420, 480, 960
                )
        );

        world.addEntity(human);
    }

    @Test
    void searchesLastSeenLocationBeforeKnownHomeWithoutKnowingRemoteDeath() {
        Entity home = new Entity(2);
        home.addComponent(new BuildingComponent("house", "Relative's home", 10, 10));
        home.addComponent(new PositionComponent(300, 300));
        world.addEntity(home);

        Entity relative = new Entity(101);
        relative.addComponent(new ResidenceComponent(2));
        HealthComponent health = new HealthComponent();
        relative.addComponent(health);
        relative.addComponent(new PositionComponent(110, 105));
        world.addEntity(relative);

        RelationshipComponent relationships = new RelationshipComponent();
        relationships.addRelationship(101, RelationshipType.PARTNER, 1);
        human.addComponent(relationships);
        InventoryComponent supplies = new InventoryComponent();
        supplies.add(ResourceType.FOOD, 10);
        supplies.add(ResourceType.WATER, 12);
        human.addComponent(supplies);
        survivors.update(world, List.of(human), 0);

        human.addComponent(new PositionComponent(220, 220));
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        relative.addComponent(new PositionComponent(600, 600));
        health.damage(100);
        survivors.update(world, List.of(human), 1800);

        MovementComponent movement = human.getComponent(MovementComponent.class).orElseThrow();
        assertTrue(movement.hasDestination());
        assertEquals(110, movement.getDestinationX());
        assertEquals(105, movement.getDestinationY());

        human.addComponent(new PositionComponent(110, 105));
        movement.clearDestination();
        survivors.update(world, List.of(human), 1860);

        assertEquals(305, movement.getDestinationX());
        assertEquals(305, movement.getDestinationY());
    }

    @Test
    void familySharesShelterTravelAndStopsFollowingWhenTheRelativeIsSeenAsAZombie() {
        var parent = new Entity(101);
        parent.addComponent(new HumanComponent("Test", "Parent", 40));
        parent.addComponent(new HealthComponent());
        parent.addComponent(new PositionComponent(110, 105));
        parent.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        var parentActivity = new ActivityComponent();
        parentActivity.setIntendedActivity(ActivityType.SEEKING_SHELTER);
        parent.addComponent(parentActivity);
        var parentMovement = new MovementComponent(1.3, 1);
        parentMovement.setDestination(210, 210);
        parent.addComponent(parentMovement);
        world.addEntity(parent);

        var shelter = new Entity(3);
        shelter.addComponent(new BuildingComponent("house", "Refuge", 20, 20));
        shelter.addComponent(new PositionComponent(200, 200));
        shelter.addComponent(new StructuralIntegrityComponent(100));
        shelter.addComponent(new BuildingOccupancyComponent(2, 4));
        world.addEntity(shelter);

        var relationships = new RelationshipComponent();
        relationships.addRelationship(101, RelationshipType.PARENT, 1);
        human.addComponent(relationships);
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        var activity = human.getComponent(ActivityComponent.class).orElseThrow();
        var movement = human.getComponent(MovementComponent.class).orElseThrow();

        survivors.update(world, List.of(human), 0);
        assertEquals(ActivityType.FOLLOWING_FAMILY, activity.getIntendedActivity());
        assertEquals(210, movement.getDestinationX());
        assertEquals(210, movement.getDestinationY());

        parent.addComponent(new PositionComponent(400, 400));
        parent.addComponent(new ZombieComponent(60));
        survivors.update(world, List.of(human), 60);
        assertEquals(ActivityType.FOLLOWING_FAMILY, activity.getIntendedActivity(),
                "The change cannot be known from across the map");

        parent.addComponent(new PositionComponent(110, 105));
        survivors.update(world, List.of(human), 120);
        assertFalse(movement.hasDestination());
        assertEquals(ActivityType.FLEEING, activity.getIntendedActivity());
        assertEquals(101L, human.getComponent(ThreatComponent.class).orElseThrow().getThreatId());
        var memory = human.getComponent(FamilySearchComponent.class).orElseThrow();
        assertNull(memory.getJourney());
        assertNull(memory.getLead());
    }

    @Test
    void onlyWitnessedFamilyReunionRelievesSeparationStress() {
        var chronicle = new EventChronicle();
        var behavior = new SurvivorBehaviorSystem(chronicle);
        var partner = new Entity(101);
        partner.addComponent(new HumanComponent("Test", "Partner", 35));
        partner.addComponent(new HealthComponent());
        partner.addComponent(new PositionComponent(110, 105));
        world.addEntity(partner);

        var relationships = new RelationshipComponent();
        relationships.addRelationship(101, RelationshipType.PARTNER, 1);
        human.addComponent(relationships);
        var psychology = new PsychologyComponent(5);
        psychology.changeStress(10);
        human.addComponent(psychology);
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        behavior.update(world, List.of(human), 0);

        partner.addComponent(new PositionComponent(400, 400));
        behavior.update(world, List.of(human), 10800);
        assertEquals(16, psychology.getStress());
        behavior.update(world, List.of(human), 10920);
        assertEquals(16, psychology.getStress());

        partner.addComponent(new PositionComponent(114, 105));
        behavior.update(world, List.of(human), 11040);
        assertEquals(16, psychology.getStress(), "A wall separates the nearby partners");

        partner.addComponent(new PositionComponent(110, 105));
        behavior.update(world, List.of(human), 11160);
        behavior.update(world, List.of(human), 11220);
        assertEquals(6, psychology.getStress());
        assertEquals(1, chronicle.getEvents().stream()
                .filter(event -> event.description().contains("reunited with")).count());
    }

    @Test
    void antibioticsTreatWoundComplicationsWithoutChangingZombieInfection() {
        var health = human.getComponent(HealthComponent.class).orElseThrow();
        health.applyWound(HealthComponent.WoundType.TRAUMA, 0, 900, 20);
        health.advanceWounds(21600);
        assertTrue(health.hasWoundComplication());
        assertTrue(health.getHealth() < 80);
        assertFalse(health.isInfected());

        assertTrue(new InfectionSystem().infect(world, human, 21600, 901L));
        human.addComponent(new OutbreakAwarenessComponent(21600, "Test"));
        var supplies = new InventoryComponent();
        supplies.add(ResourceType.FOOD, 10);
        supplies.add(ResourceType.WATER, 12);
        supplies.add(ResourceType.ANTIBIOTICS, 1);
        human.addComponent(supplies);
        survivors.update(world, List.of(human), 21600);

        assertEquals(0, supplies.getAmount(ResourceType.ANTIBIOTICS));
        assertFalse(health.hasWoundComplication());
        assertTrue(health.isInfected());
        assertTrue(human.hasComponent(InfectionComponent.class));
        double remainingHealth = health.getHealth();
        health.advanceWounds(21660);
        assertEquals(remainingHealth, health.getHealth());
    }

    @Test
    void disinfectingASevereWoundPreventsItsComplication() {
        var health = human.getComponent(HealthComponent.class).orElseThrow();
        health.applyWound(HealthComponent.WoundType.TRAUMA, 0, 900, 20);
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        var supplies = new InventoryComponent();
        supplies.add(ResourceType.FOOD, 10);
        supplies.add(ResourceType.WATER, 12);
        supplies.add(ResourceType.DISINFECTANT, 1);
        human.addComponent(supplies);
        survivors.update(world, List.of(human), 0);

        assertEquals(0, supplies.getAmount(ResourceType.DISINFECTANT));
        assertEquals(HealthComponent.WoundStatus.DISINFECTED, health.getWounds().getFirst().status());
        health.advanceWounds(86400);
        assertFalse(health.hasWoundComplication());
        assertEquals(80, health.getHealth());
    }

    @Test
    void painkillersProvideTemporaryReliefWithoutHealing() {
        var health = human.getComponent(HealthComponent.class).orElseThrow();
        health.applyWound(HealthComponent.WoundType.TRAUMA, 0, 900, 20);
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        var supplies = new InventoryComponent();
        supplies.add(ResourceType.FOOD, 10);
        supplies.add(ResourceType.WATER, 12);
        supplies.add(ResourceType.PAINKILLERS, 2);
        human.addComponent(supplies);

        survivors.update(world, List.of(human), 0);
        survivors.update(world, List.of(human), 60);
        assertEquals(1, supplies.getAmount(ResourceType.PAINKILLERS));
        assertEquals(80, health.getHealth());
        assertTrue(health.hasUntreatedWound());
        assertTrue(health.hasPainRelief(5399));
        assertFalse(health.hasPainRelief(5400));
    }

    @Test
    void sharingRequiresVisibilityAndBuildsTrustInTheDonor() {
        human.addComponent(new PositionComponent(110, 105));
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        InventoryComponent stock = new InventoryComponent();
        stock.add(ResourceType.FOOD, 5);
        human.addComponent(stock);
        PersonalityComponent personality = new PersonalityComponent();
        personality.set(PersonalityAttribute.EMPATHY, 1);
        personality.set(PersonalityAttribute.SELFISHNESS, 0);
        human.addComponent(personality);

        Entity recipient = new Entity(102);
        recipient.addComponent(new HumanComponent("Test", "Neighbor", 30));
        recipient.addComponent(new PositionComponent(113, 105));
        recipient.addComponent(new HealthComponent());
        recipient.addComponent(new NeedsComponent(100, 0, 0));
        InventoryComponent received = new InventoryComponent();
        recipient.addComponent(received);
        world.addEntity(recipient);

        CooperationSystem cooperation = new CooperationSystem();
        EventChronicle chronicle = new EventChronicle();
        cooperation.update(world, 0, chronicle);
        assertEquals(0, received.getAmount(ResourceType.FOOD));

        double donorTrust = TrustModel.getTrust(human, recipient.getId());
        double recipientTrust = TrustModel.getTrust(recipient, human.getId());
        recipient.addComponent(new PositionComponent(109, 105));
        cooperation.update(world, 30, chronicle);

        assertEquals(2, received.getAmount(ResourceType.FOOD));
        assertEquals(donorTrust, TrustModel.getTrust(human, recipient.getId()));
        assertTrue(TrustModel.getTrust(recipient, human.getId()) > recipientTrust);
    }

    @Test
    void selfTreatmentConsumesOneBandageAndPreservesInfection() {
        InventoryComponent inventory = new InventoryComponent();
        inventory.add(ResourceType.FOOD, 10);
        inventory.add(ResourceType.WATER, 12);
        inventory.add(ResourceType.BANDAGES, 2);
        human.addComponent(inventory);
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        HealthComponent health = human.getComponent(HealthComponent.class).orElseThrow();
        health.applyWound(HealthComponent.WoundType.BITE, 0, 900, 12);
        new InfectionSystem().infect(world, human, 0, 900L);
        InfectionComponent infection = human.getComponent(InfectionComponent.class).orElseThrow();

        survivors.update(world, List.of(human), 60);

        assertEquals(91, health.getHealth());
        assertEquals(1, inventory.getAmount(ResourceType.BANDAGES));
        assertEquals(60, health.getWounds().getFirst().treatedAt());
        assertTrue(health.isInfected());
        assertSame(infection, human.getComponent(InfectionComponent.class).orElseThrow());

        survivors.update(world, List.of(human), 120);
        assertEquals(1, inventory.getAmount(ResourceType.BANDAGES));
        assertEquals(91, health.getHealth());
    }

    @Test
    void observedBiteCanTriggerIsolationWithoutInfection() {
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        InventoryComponent inventory = new InventoryComponent();
        inventory.add(ResourceType.FOOD, 10);
        inventory.add(ResourceType.WATER, 12);
        human.addComponent(inventory);
        PersonalityComponent personality = new PersonalityComponent();
        personality.set(PersonalityAttribute.EMPATHY, 1);
        personality.set(PersonalityAttribute.CAUTIOUSNESS, 1);
        personality.set(PersonalityAttribute.SELFISHNESS, 0);
        human.addComponent(personality);
        HealthComponent health = human.getComponent(HealthComponent.class).orElseThrow();
        health.applyWound(HealthComponent.WoundType.BITE, 0, 900, 12);

        survivors.update(world, List.of(human), 60);

        ActivityComponent activity = human.getComponent(ActivityComponent.class).orElseThrow();
        MovementComponent movement = human.getComponent(MovementComponent.class).orElseThrow();
        assertEquals(ActivityType.ISOLATING, activity.getCurrentActivity());
        assertTrue(movement.hasDestination());
        assertFalse(health.isInfected());

        human.addComponent(new PositionComponent(movement.getDestinationX(), movement.getDestinationY()));
        survivors.update(world, List.of(human), 120);
        assertFalse(movement.hasDestination());
        assertEquals(ActivityType.ISOLATING, activity.getCurrentActivity());

        survivors.update(world, List.of(human), BiteIsolationComponent.PRECAUTION_SECONDS);
        assertNotEquals(ActivityType.ISOLATING, activity.getCurrentActivity());
    }

    @Test
    void hiddenInfectionByItselfDoesNotTriggerIsolation() {
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        new InfectionSystem().infect(world, human, 0, 900L);

        survivors.update(world, List.of(human), 60);

        assertFalse(human.hasComponent(BiteIsolationComponent.class));
        assertNotEquals(ActivityType.ISOLATING,
                human.getComponent(ActivityComponent.class).orElseThrow().getCurrentActivity());
    }

    @Test
    void localBarterExchangesSurplusAndBuildsMutualTrust() {
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        human.addComponent(new NeedsComponent(0, 40, 0));
        InventoryComponent food = new InventoryComponent();
        food.add(ResourceType.FOOD, 5);
        human.addComponent(food);

        var neighbor = new Entity(102);
        neighbor.addComponent(new HumanComponent("Test", "Neighbor", 30));
        neighbor.addComponent(new HealthComponent());
        neighbor.addComponent(new PositionComponent(106, 105));
        neighbor.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        neighbor.addComponent(new NeedsComponent(40, 0, 0));
        InventoryComponent water = new InventoryComponent();
        water.add(ResourceType.WATER, 5);
        neighbor.addComponent(water);
        world.addEntity(neighbor);

        TrustModel.getOrCreate(human).initialize(neighbor.getId(), 7);
        TrustModel.getOrCreate(neighbor).initialize(human.getId(), 7);
        new CooperationSystem().update(world, 300, new EventChronicle());

        assertEquals(4, food.getAmount(ResourceType.FOOD));
        assertEquals(1, food.getAmount(ResourceType.WATER));
        assertEquals(1, water.getAmount(ResourceType.FOOD));
        assertEquals(4, water.getAmount(ResourceType.WATER));
        assertTrue(TrustModel.getTrust(human, neighbor.getId()) > 7);
        assertTrue(TrustModel.getTrust(neighbor, human.getId()) > 7);
    }

    @Test
    void thirstySurvivorLearnsAboutStockFromALocalTrustedWitness() {
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        human.addComponent(new InventoryComponent());
        var depot = new Entity(77);
        depot.addComponent(new BuildingComponent("warehouse", "Storage", 20, 20));
        depot.addComponent(new PositionComponent(700, 700));
        depot.addComponent(new InventoryComponent());
        world.addEntity(depot);
        var sightings = new BuildingKnowledgeComponent();
        sightings.observeSupply(77, ResourceType.WATER, 14, 0);
        human.addComponent(sightings);

        var neighbor = new Entity(102);
        neighbor.addComponent(new HumanComponent("Test", "Neighbor", 35));
        neighbor.addComponent(new HealthComponent());
        neighbor.addComponent(new PositionComponent(108, 105));
        neighbor.addComponent(new InventoryComponent());
        neighbor.addComponent(new NeedsComponent(0, 70, 0));
        world.addEntity(neighbor);
        TrustModel.getOrCreate(human).initialize(neighbor.getId(), 8);
        TrustModel.getOrCreate(neighbor).initialize(human.getId(), 8);

        new CooperationSystem().update(world, 300, new EventChronicle());

        var knowledge = neighbor.getComponent(BuildingKnowledgeComponent.class).orElseThrow();
        assertTrue(knowledge.knows(77));
        var memory = knowledge.freshSupply(77, ResourceType.WATER, 300);
        assertEquals(14, memory.amount());
        assertEquals(0, memory.observedAt());
        assertFalse(memory.firsthand());
        assertEquals(0, neighbor.getComponent(InventoryComponent.class).orElseThrow().getAmount(ResourceType.WATER));
    }

    @Test
    void trustedMedicTreatsVisibleTraumaWithoutDiscoveringAHiddenBite() {
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        var skill = new SkillComponent();
        skill.setLevel(SkillType.FIRST_AID, 65);
        human.addComponent(skill);
        var supplies = new InventoryComponent();
        supplies.add(ResourceType.BANDAGES, 1);
        human.addComponent(supplies);

        var patient = new Entity(102);
        patient.addComponent(new HumanComponent("Test", "Patient", 35));
        patient.addComponent(new PositionComponent(108, 105));
        var health = new HealthComponent();
        health.applyWound(HealthComponent.WoundType.TRAUMA, 0, 900, 20);
        health.applyWound(HealthComponent.WoundType.BITE, 0, 901, 30);
        health.setInfected(true);
        patient.addComponent(health);
        world.addEntity(patient);
        TrustModel.getOrCreate(human).initialize(patient.getId(), 8);
        TrustModel.getOrCreate(patient).initialize(human.getId(), 8);

        var chronicle = new EventChronicle();
        new CooperationSystem().update(world, 300, chronicle);
        assertEquals(0, supplies.getAmount(ResourceType.BANDAGES));
        assertTrue(health.getWounds().getFirst().isTreated());
        assertFalse(health.getWounds().getLast().isTreated());
        assertTrue(health.isInfected());
        assertTrue(TrustModel.getTrust(patient, human.getId()) > 8);
        assertEquals(1, chronicle.getTotalEvents());
    }

    @Test
    void skilledSurvivorPlantsForAForecastShortageAndHarvestsWhenReady() {
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        human.addComponent(new InventoryComponent());
        SkillComponent skills = new SkillComponent();
        skills.setLevel(SkillType.AGRICULTURE, 50);
        human.addComponent(skills);

        Entity home = world.getEntity(1).orElseThrow();
        InventoryComponent stock = new InventoryComponent();
        stock.add(ResourceType.FOOD, 4);
        stock.add(ResourceType.WATER, 12);
        stock.add(ResourceType.SEEDS, 2);
        stock.add(ResourceType.FERTILIZER, 1);
        home.addComponent(stock);
        FarmComponent farm = new FarmComponent();
        home.addComponent(farm);

        survivors.update(world, List.of(human), 60);
        assertTrue(farm.hasCrop());
        assertEquals(0, stock.getAmount(ResourceType.FERTILIZER));
        assertEquals(24, farm.getProjectedFood());
        assertEquals(0, stock.getAmount(ResourceType.SEEDS));
        assertEquals(4, stock.getAmount(ResourceType.FOOD));
        assertEquals(60 + FarmComponent.GROWTH_SECONDS, farm.getReadyAt());

        survivors.update(world, List.of(human), farm.getReadyAt() - 60);
        assertEquals(4, stock.getAmount(ResourceType.FOOD));

        survivors.update(world, List.of(human), farm.getReadyAt());
        assertEquals(28, stock.getAmount(ResourceType.FOOD));
        assertEquals(2, stock.getAmount(ResourceType.SEEDS));
        assertFalse(farm.hasCrop());
    }

    @Test
    void desperateTheftTransfersRealSuppliesAndLowersVictimTrust() {
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        human.addComponent(new NeedsComponent(95, 0, 0));
        var personality = new PersonalityComponent();
        personality.set(PersonalityAttribute.SELFISHNESS, 0.95);
        human.addComponent(personality);
        var thiefStock = new InventoryComponent();
        human.addComponent(thiefStock);

        var victim = new Entity(102);
        victim.addComponent(new HumanComponent("Test", "Neighbor", 30));
        victim.addComponent(new PositionComponent(106, 105));
        victim.addComponent(new HealthComponent());
        var food = new InventoryComponent();
        food.add(ResourceType.FOOD, 3);
        victim.addComponent(food);
        world.addEntity(victim);
        TrustModel.getOrCreate(human).initialize(victim.getId(), 4);
        TrustModel.getOrCreate(victim).initialize(human.getId(), 4);

        new CooperationSystem().update(world, 300, new EventChronicle());

        assertEquals(1, thiefStock.getAmount(ResourceType.FOOD));
        assertEquals(2, food.getAmount(ResourceType.FOOD));
        assertTrue(TrustModel.getTrust(victim, human.getId()) < 4);
        assertEquals(4, TrustModel.getTrust(human, victim.getId()));
    }

    @Test
    void unawareHumanRemainsUnaware() {

        awareness.update(List.of(human), 0);

        assertFalse(
                human.hasComponent(
                        OutbreakAwarenessComponent.class
                )
        );
    }

    @Test
    void zombieEncounterCreatesAwareness() {

        ThreatComponent threat = new ThreatComponent();

        threat.observe(200, 300, 300, 0);

        human.addComponent(threat);

        awareness.update(List.of(human), 0);

        assertTrue(
                human.hasComponent(
                        OutbreakAwarenessComponent.class
                )
        );
    }

    @Test
    void awarenessDoesNotExpireWithDangerMemory() {

        ThreatComponent threat = new ThreatComponent();

        threat.observe(200, 300, 300, 0);

        human.addComponent(threat);

        awareness.update(List.of(human), 0);

        threat.forgetExpired(
                ThreatComponent.MEMORY_DURATION + 60
        );

        threat.resumeNormal();

        assertTrue(threat.getMemories().isEmpty());

        assertTrue(
                human.hasComponent(
                        OutbreakAwarenessComponent.class
                )
        );
    }

    @Test
    void patientZeroIsNotAutomaticallyAware() {

        human.addComponent(
                new InfectionComponent(
                        0, 3600, 7200, null
                )
        );

        awareness.update(List.of(human), 0);

        assertFalse(
                human.hasComponent(
                        OutbreakAwarenessComponent.class
                )
        );
    }

    @Test
    void zombieBiteCreatesAwareness() {

        human.addComponent(
                new InfectionComponent(
                        0, 3600, 7200, 200L
                )
        );

        awareness.update(List.of(human), 0);

        assertTrue(
                human.hasComponent(
                        OutbreakAwarenessComponent.class
                )
        );
    }

    @Test
    void awarenessDoesNotInterruptActiveEscape() {

        ThreatComponent threat = new ThreatComponent();

        threat.observe(200, 300, 300, 0);

        human.addComponent(threat);

        movement().setDestination(50, 50);

        awareness.update(List.of(human), 0);

        assertTrue(movement().hasDestination());

        assertEquals(
                50,
                movement().getDestinationX(),
                0.001
        );
    }

    @Test
    void awareSurvivorStopsWorkingDuringWorkHours() {

        makeAware();

        activity().setCurrentActivity(
                ActivityType.WORKING
        );

        activity().setIntendedActivity(
                ActivityType.WORKING
        );

        long noon = 12 * 3600L;

        survivors.update(
                world, List.of(human), noon
        );

        assertNotEquals(
                ActivityType.WORKING,
                activity().getCurrentActivity()
        );

        assertNotEquals(
                ActivityType.WORKING,
                activity().getIntendedActivity()
        );

        assertFalse(movement().hasDestination());
    }

    @Test
    void exhaustedSurvivorSleepsDuringDaytime() {

        makeAware();

        human.addComponent(
                new NeedsComponent(0, 0, 90)
        );

        survivors.update(
                world,
                List.of(human),
                12 * 3600L
        );

        assertEquals(
                ActivityType.SLEEPING,
                activity().getCurrentActivity()
        );
    }

    @Test
    void restedSurvivorDoesNotNeedScheduledSleep() {

        makeAware();

        survivors.update(
                world,
                List.of(human),
                23 * 3600L
        );

        assertNotEquals(
                ActivityType.SLEEPING,
                activity().getCurrentActivity()
        );
    }

    @Test
    void survivorReturnsToKnownSafeHome() {

        makeAware();

        human.addComponent(
                new PositionComponent(200, 105)
        );

        survivors.update(
                world, List.of(human), 60
        );

        assertTrue(movement().hasDestination());

        assertEquals(
                106,
                movement().getDestinationX(),
                0.001
        );

        assertEquals(
                105,
                movement().getDestinationY(),
                0.001
        );
    }

    @Test
    void survivorDoesNotReturnToDangerousHome() {

        makeAware();

        human.addComponent(
                new PositionComponent(200, 105)
        );

        ThreatComponent threat = new ThreatComponent();

        threat.rememberDanger(105, 105, 0);

        human.addComponent(threat);

        survivors.update(
                world, List.of(human), 60
        );

        assertFalse(movement().hasDestination());

        assertEquals(
                ActivityType.SEEKING_SHELTER,
                activity().getCurrentActivity()
        );
    }

    @Test
    void awareSurvivorRemainsAwareInEngine() {

        makeAware();

        SimulationEngine engine =
                new SimulationEngine(world, 0);

        engine.setPaused(false);
        engine.update(2);

        assertEquals(
                1,
                engine.getAwareSurvivorCount()
        );

        assertTrue(
                human.hasComponent(
                        OutbreakAwarenessComponent.class
                )
        );
    }

    private void makeAware() {

        human.addComponent(
                new OutbreakAwarenessComponent(
                        0,
                        "Test awareness"
                )
        );
    }

    private MovementComponent movement() {

        return human.getComponent(
                MovementComponent.class
        ).orElseThrow();
    }

    private ActivityComponent activity() {

        return human.getComponent(
                ActivityComponent.class
        ).orElseThrow();
    }
}
