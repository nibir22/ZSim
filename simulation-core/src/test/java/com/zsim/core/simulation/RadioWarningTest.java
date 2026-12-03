package com.zsim.core.simulation;

import com.zsim.core.communication.DangerReport;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.infrastructure.InfrastructureConfig;
import com.zsim.core.simulation.systems.InfrastructureSystem;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.simulation.systems.CommunicationSystem;
import com.zsim.core.simulation.systems.ZombieBehaviorSystem;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RadioWarningTest {

    @Test
    void poweredRadiosRelayAnExistingReportOnTheHour() {
        var world = new WorldState("Radio test", 1, new TileMap(80, 80, 10));
        Entity speaker = radioOperator(world, 1, 100);
        Entity listener = radioOperator(world, 2, 300);
        Entity outOfRange = radioOperator(world, 3, 600);
        Entity skeptic = radioOperator(world, 4, 330);
        TrustComponent trust = new TrustComponent();
        trust.initialize(speaker.getId(), 1);
        skeptic.addComponent(trust);
        speaker.addComponent(new OutbreakAwarenessComponent(3500, "Test"));
        CommunicationComponent knowledge = new CommunicationComponent();
        knowledge.receive(new DangerReport(1, 3500, 105.0, 100.0, 0.9, 0));
        speaker.addComponent(knowledge);

        var chronicle = new EventChronicle();
        var system = new CommunicationSystem(chronicle);
        var people = List.of(speaker, listener, outOfRange, skeptic);
        var zombies = new ZombieBehaviorSystem();

        system.update(world, people, zombies, 3599);
        assertFalse(listener.hasComponent(CommunicationComponent.class));

        system.update(world, people, zombies, 3600);

        DangerReport received = listener.getComponent(CommunicationComponent.class)
                .orElseThrow().getReports().getFirst();
        assertEquals(1, received.originalSourceId());
        assertEquals(1, received.relayCount());
        assertTrue(received.credibility() < 0.9);
        double skepticalConfidence = skeptic.getComponent(CommunicationComponent.class)
                .orElseThrow().getReports().getFirst().credibility();
        assertTrue(skepticalConfidence < received.credibility());
        assertEquals(1, speaker.getComponent(InventoryComponent.class).orElseThrow()
                .getAmount(ResourceType.BATTERIES));
        assertEquals(1, chronicle.getTotalEvents());
        assertFalse(outOfRange.hasComponent(CommunicationComponent.class));
    }

    @Test
    void quietFactionStillWarnsPeopleWithinSpeakingRange() {
        var world = new WorldState("Quiet shelter warning", 1, new TileMap(80, 80, 10));
        var shelter = new Entity(10);
        shelter.addComponent(new BuildingComponent("house", "Quiet shelter", 10, 10));
        shelter.addComponent(new PositionComponent(76, 96));
        world.addEntity(shelter);
        Entity speaker = radioOperator(world, 1, 100);
        Entity nearby = radioOperator(world, 2, 110);
        Entity fartherAway = radioOperator(world, 3, 125);
        Entity threat = radioOperator(world, 4, 115);
        var faction = new FactionComponent(1, shelter.getId(), 0, speaker.getId(),
                FactionComponent.AdmissionRule.CLOSE_TIES);
        faction.addMember(speaker.getId());
        speaker.addComponent(faction);
        speaker.addComponent(new OutbreakAwarenessComponent(1, "Test"));
        var memory = new ThreatComponent();
        memory.observe(threat.getId(), 115, 100, 1);
        speaker.addComponent(memory);

        var system = new CommunicationSystem();
        system.update(world, List.of(speaker, nearby, fartherAway), new ZombieBehaviorSystem(), 1);
        assertTrue(nearby.hasComponent(CommunicationComponent.class));
        assertFalse(fartherAway.hasComponent(CommunicationComponent.class));
    }

    @Test
    void operatingGeneratorPowersABuildingRadioWithoutDrainingItsBatteries() {
        var world = new WorldState("Backup radio", 2, new TileMap(80, 80, 10));
        var station = new Entity(10);
        station.addComponent(new BuildingComponent("warehouse", "Radio station", 20, 20));
        station.addComponent(new PositionComponent(95, 95));
        station.addComponent(new StructuralIntegrityComponent(100));
        station.addComponent(new BuildingPowerComponent());
        var stock = new InventoryComponent();
        stock.add(ResourceType.COMMUNICATION_EQUIPMENT, 1);
        station.addComponent(stock);
        world.addEntity(station);
        Entity speaker = radioOperator(world, 1, 100);
        speaker.getComponent(InventoryComponent.class).orElseThrow().clear();
        Entity listener = radioOperator(world, 2, 300);

        long failure = InfrastructureConfig.ELECTRICITY_FAILURE;
        speaker.addComponent(new OutbreakAwarenessComponent(failure - 60, "Test"));
        var memory = new CommunicationComponent();
        memory.receive(new DangerReport(speaker.getId(), failure - 60, 106.0, 100.0, 0.9, 0));
        speaker.addComponent(memory);

        var chronicle = new EventChronicle();
        var infrastructure = new InfrastructureSystem();
        var communication = new CommunicationSystem(chronicle);
        var zombies = new ZombieBehaviorSystem();
        var people = List.of(speaker, listener);
        infrastructure.update(world, 0, failure, chronicle);
        communication.update(world, people, zombies, failure, infrastructure);
        assertFalse(listener.hasComponent(CommunicationComponent.class));

        stock.add(ResourceType.DIESEL, 1);
        memory.receive(new DangerReport(speaker.getId(), failure + 3540, 106.0, 100.0, 0.9, 0));
        infrastructure.update(world, 0, failure + 3600, chronicle);
        communication.update(world, people, zombies, failure + 3600, infrastructure);
        assertTrue(infrastructure.isBuildingPowered(station));
        assertEquals(0, stock.getAmount(ResourceType.DIESEL));
        assertEquals(0, stock.getAmount(ResourceType.BATTERIES));
        assertEquals(speaker.getId(), listener.getComponent(CommunicationComponent.class).orElseThrow()
                .getReports().getFirst().originalSourceId());
    }

    @Test
    void missingPersonCallUsesBatteryAndReturnsAWitnessedLocation() {
        var world = new WorldState("Family radio", 2, new TileMap(80, 80, 10));
        Entity caller = radioOperator(world, 1, 100);
        Entity witness = radioOperator(world, 2, 330);
        Entity relative = radioOperator(world, 3, 340);
        relative.getComponent(InventoryComponent.class).orElseThrow().clear();
        caller.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        TrustComponent trust = new TrustComponent();
        trust.initialize(witness.getId(), 8);
        caller.addComponent(trust);
        trust = new TrustComponent();
        trust.initialize(caller.getId(), 8);
        witness.addComponent(trust);

        var search = new FamilySearchComponent();
        var formerHome = new PositionComponent(650, 400);
        search.rememberPlaces(relative.getId(), List.of(formerHome));
        search.setLead(new FamilySearchComponent.Lead(relative.getId(), formerHome, 1));
        caller.addComponent(search);
        var chronicle = new EventChronicle();
        var system = new CommunicationSystem(chronicle);
        var people = List.of(caller, witness, relative);

        system.update(world, people, new ZombieBehaviorSystem(), 7200);
        assertEquals(new PositionComponent(340, 100), search.leads(relative.getId(), 7200).getFirst());
        assertEquals(1, caller.getComponent(InventoryComponent.class).orElseThrow().getAmount(ResourceType.BATTERIES));
        assertEquals(1, witness.getComponent(InventoryComponent.class).orElseThrow().getAmount(ResourceType.BATTERIES));
        assertEquals(1, chronicle.getEvents().stream().filter(event -> event.description().contains("radioed a sighting")).count());

        relative.addComponent(new PositionComponent(720, 550));
        system.update(world, people, new ZombieBehaviorSystem(), 14400);
        assertEquals(new PositionComponent(340, 100), search.leads(relative.getId(), 14400).getFirst());
        assertEquals(1, witness.getComponent(InventoryComponent.class).orElseThrow().getAmount(ResourceType.BATTERIES));
    }

    @Test
    void fixedRadioStationsCanExchangeWarningsBeyondPortableRange() {
        var world = new WorldState("Radio stations", 2, new TileMap(150, 30, 10));
        Entity speaker = radioOperator(world, 1, 100);
        Entity listener = radioOperator(world, 2, 1000);

        for (Entity operator : List.of(speaker, listener)) {
            var station = new Entity(operator.getId() + 10);
            station.addComponent(new BuildingComponent("warehouse", "Radio station", 20, 20));
            var position = operator.getComponent(PositionComponent.class).orElseThrow();
            station.addComponent(new PositionComponent(position.x() - 5, position.y() - 5));
            station.addComponent(new StructuralIntegrityComponent(100));
            var stock = new InventoryComponent();
            stock.add(ResourceType.COMMUNICATION_EQUIPMENT, 1);
            station.addComponent(stock);
            world.addEntity(station);
        }

        speaker.addComponent(new OutbreakAwarenessComponent(3590, "Test"));
        var infrastructure = new InfrastructureSystem();
        var system = new CommunicationSystem();
        system.update(world, List.of(speaker, listener), new ZombieBehaviorSystem(), 3600, infrastructure);
        assertEquals(speaker.getId(), listener.getComponent(CommunicationComponent.class).orElseThrow()
                .getReports().getFirst().originalSourceId());
        assertEquals(2, speaker.getComponent(InventoryComponent.class).orElseThrow().getAmount(ResourceType.BATTERIES));
    }

    private Entity radioOperator(WorldState world, long id, double x) {
        var operator = new Entity(id);
        operator.addComponent(new HumanComponent("Test", "Radio Operator", 30));
        operator.addComponent(new HealthComponent());
        operator.addComponent(new PositionComponent(x, 100));
        var radio = new InventoryComponent();
        radio.add(ResourceType.COMMUNICATION_EQUIPMENT, 1);
        radio.add(ResourceType.BATTERIES, 2);
        operator.addComponent(radio);
        world.addEntity(operator);
        return operator;
    }
}
