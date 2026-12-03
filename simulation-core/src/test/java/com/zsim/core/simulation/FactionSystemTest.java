package com.zsim.core.simulation;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.simulation.systems.CooperationSystem;
import com.zsim.core.simulation.systems.FactionSystem;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.skills.SkillType;
import com.zsim.core.social.TrustEventType;
import com.zsim.core.social.TrustModel;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FactionSystemTest {

    @Test
    void groupsFormAndAdmitNewMembersThroughLocalMutualTrust() {
        var world = new WorldState("Shelter groups", 1, new TileMap(20, 20, 10));
        var home = new Entity(10);
        home.addComponent(new BuildingComponent("house", "House", 20, 20));
        home.addComponent(new PositionComponent(50, 50));
        world.addEntity(home);

        Entity first = survivor(world, 1, 55);
        Entity leader = survivor(world, 2, 56);
        Entity applicant = survivor(world, 3, 110);
        var skills = new SkillComponent();
        skills.setLevel(SkillType.LEADERSHIP, 80);
        leader.addComponent(skills);
        var personality = new PersonalityComponent();
        personality.set(PersonalityAttribute.DISCIPLINE, 0.9);
        personality.set(PersonalityAttribute.SELFISHNESS, 0.7);
        leader.addComponent(personality);
        TrustModel.getOrCreate(first).initialize(2, 8);
        TrustModel.getOrCreate(leader).initialize(1, 8);
        TrustModel.getOrCreate(leader).initialize(3, 8);
        TrustModel.getOrCreate(applicant).initialize(2, 8);

        var system = new FactionSystem();
        var chronicle = new EventChronicle();
        var people = List.of(first, leader, applicant);
        system.update(world, people, 300, chronicle);

        var faction = first.getComponent(FactionComponent.class).orElseThrow();
        assertSame(faction, leader.getComponent(FactionComponent.class).orElseThrow());
        assertEquals(2, faction.getLeaderId());
        assertEquals(FactionComponent.AdmissionRule.SKILLS_OR_SUPPLIES, faction.getAdmissionRule());
        assertEquals(2, faction.getMembers().size());
        assertFalse(applicant.hasComponent(FactionComponent.class));

        applicant.addComponent(new PositionComponent(57, 55));
        system.update(world, people, 600, chronicle);
        assertFalse(applicant.hasComponent(FactionComponent.class));

        var supplies = new InventoryComponent();
        supplies.add(ResourceType.FOOD, 4);
        applicant.addComponent(supplies);
        system.update(world, people, 900, chronicle);
        system.update(world, people, 1200, chronicle);

        assertSame(faction, applicant.getComponent(FactionComponent.class).orElseThrow());
        assertEquals(3, faction.getMembers().size());
    }

    @Test
    void witnessingALeadersDeathPromotesAPresentMemberAndFreesAnAdmissionSlot() {
        var world = new WorldState("Shelter succession", 1, new TileMap(20, 20, 10));
        var home = new Entity(10);
        home.addComponent(new BuildingComponent("house", "House", 20, 20));
        home.addComponent(new PositionComponent(50, 50));
        world.addEntity(home);

        var faction = new FactionComponent(1, home.getId(), 300, 1, FactionComponent.AdmissionRule.MUTUAL_TRUST);
        var people = new ArrayList<Entity>();
        for (int id = 1; id <= 8; id++) {
            Entity member = survivor(world, id, 54 + id);
            faction.addMember(member.getId());
            member.addComponent(faction);
            people.add(member);
        }
        Entity formerLeader = people.get(0);
        Entity successor = people.get(2);
        var skills = new SkillComponent();
        skills.setLevel(SkillType.LEADERSHIP, 75);
        successor.addComponent(skills);
        Entity applicant = survivor(world, 9, 64);
        TrustModel.getOrCreate(applicant).initialize(successor.getId(), 8);
        TrustModel.getOrCreate(successor).initialize(applicant.getId(), 8);
        people.add(applicant);

        var chronicle = new EventChronicle();
        var system = new FactionSystem();
        formerLeader.addComponent(new PositionComponent(110, 110));
        formerLeader.getComponent(HealthComponent.class).orElseThrow().damage(100);
        system.update(world, people, 600, chronicle);

        assertEquals(formerLeader.getId(), faction.getLeaderId());
        assertEquals(8, faction.getActiveMemberCount());
        assertFalse(applicant.hasComponent(FactionComponent.class));

        formerLeader.addComponent(new PositionComponent(55, 55));
        system.update(world, people, 900, chronicle);
        system.update(world, people, 1200, chronicle);

        assertEquals(successor.getId(), faction.getLeaderId());
        assertEquals(8, faction.getActiveMemberCount());
        assertEquals(9, faction.getMemberCount());
        assertFalse(faction.isActiveMember(formerLeader.getId()));
        assertSame(faction, applicant.getComponent(FactionComponent.class).orElseThrow());
        assertEquals(1, chronicle.getEvents().stream()
                .filter(event -> event.description().contains("took over shelter group")).count());
    }

    @Test
    void localBarterCanCreateAnAllianceAndWitnessedTheftCanEndIt() {
        var world = new WorldState("Shelter diplomacy", 1, new TileMap(20, 20, 10));
        Entity first = survivor(world, 1, 55);
        Entity second = survivor(world, 2, 150);
        var firstGroup = new FactionComponent(1, 10, 0, first.getId(), FactionComponent.AdmissionRule.MUTUAL_TRUST);
        var secondGroup = new FactionComponent(2, 11, 0, second.getId(), FactionComponent.AdmissionRule.MUTUAL_TRUST);
        firstGroup.addMember(first.getId());
        secondGroup.addMember(second.getId());
        first.addComponent(firstGroup);
        second.addComponent(secondGroup);
        first.addComponent(new NeedsComponent(40, 0, 0));
        second.addComponent(new NeedsComponent(0, 40, 0));
        var firstStock = new InventoryComponent();
        firstStock.add(ResourceType.WATER, 10);
        first.addComponent(firstStock);
        var secondStock = new InventoryComponent();
        secondStock.add(ResourceType.FOOD, 10);
        second.addComponent(secondStock);
        TrustModel.getOrCreate(first).initialize(second.getId(), 7);
        TrustModel.getOrCreate(second).initialize(first.getId(), 7);

        var system = new CooperationSystem();
        var chronicle = new EventChronicle();
        system.update(world, 0, chronicle);
        assertEquals(0, firstStock.getAmount(ResourceType.FOOD));

        second.addComponent(new PositionComponent(56, 55));
        system.update(world, 30, chronicle);
        assertEquals(1, firstStock.getAmount(ResourceType.FOOD));
        assertEquals(1, secondStock.getAmount(ResourceType.WATER));
        assertFalse(firstGroup.isAlliedWith(secondGroup.getId()));

        firstStock.remove(ResourceType.FOOD, 1);
        secondStock.remove(ResourceType.WATER, 1);
        system.update(world, 330, chronicle);
        assertTrue(firstGroup.isAlliedWith(secondGroup.getId()));
        assertTrue(secondGroup.isAlliedWith(firstGroup.getId()));

        for (Entity negotiator : List.of(first, second)) {
            var personality = new PersonalityComponent();
            personality.set(PersonalityAttribute.SELFISHNESS, 1);
            personality.set(PersonalityAttribute.EMPATHY, 0);
            negotiator.addComponent(personality);
        }
        TrustModel.getOrCreate(first).change(second.getId(), 7, -5, TrustEventType.BROKEN_PROMISE,
                580, "Lost personal trust");
        firstStock.clear();
        secondStock.add(ResourceType.WATER, 3);
        first.addComponent(new NeedsComponent(0, 100, 0));
        second.addComponent(new NeedsComponent(0, 0, 0));
        system.update(world, 630, chronicle);
        assertEquals(1, firstStock.getAmount(ResourceType.WATER));
        assertEquals(3, secondStock.getAmount(ResourceType.WATER));
        assertFalse(firstGroup.isAlliedWith(secondGroup.getId()));
        assertFalse(secondGroup.isAlliedWith(firstGroup.getId()));
        assertEquals(1, chronicle.getEvents().stream()
                .filter(event -> event.description().contains("formed an alliance")).count());
        assertEquals(1, chronicle.getEvents().stream()
                .filter(event -> event.description().contains("one leader stole supplies")).count());
    }

    @Test
    void groupsChooseASkilledSupplyRunnerWhenShortAndReleaseTheRoleWhenRestocked() {
        var world = new WorldState("Shelter responsibilities", 1, new TileMap(20, 20, 10));
        var home = new Entity(10);
        home.addComponent(new BuildingComponent("house", "House", 20, 20));
        home.addComponent(new PositionComponent(50, 50));
        var supplies = new InventoryComponent();
        home.addComponent(supplies);
        world.addEntity(home);

        Entity leader = survivor(world, 1, 55);
        Entity scout = survivor(world, 2, 56);
        var group = new FactionComponent(1, home.getId(), 0, leader.getId(), FactionComponent.AdmissionRule.MUTUAL_TRUST);
        for (Entity member : List.of(leader, scout)) {
            group.addMember(member.getId());
            member.addComponent(group);
        }
        var skill = new SkillComponent();
        skill.setLevel(SkillType.SCAVENGING, 75);
        scout.addComponent(skill);

        var system = new FactionSystem();
        var chronicle = new EventChronicle();
        system.update(world, List.of(leader, scout), 300, chronicle);
        assertEquals(scout.getId(), group.getSupplyRunnerId());

        scout.addComponent(new PositionComponent(110, 110));
        system.update(world, List.of(leader, scout), 600, chronicle);
        assertEquals(scout.getId(), group.getSupplyRunnerId());

        scout.addComponent(new PositionComponent(56, 55));
        supplies.add(ResourceType.FOOD, 10);
        supplies.add(ResourceType.WATER, 10);
        system.update(world, List.of(leader, scout), 900, chronicle);
        assertEquals(-1, group.getSupplyRunnerId());
    }

    private Entity survivor(WorldState world, long id, double x) {
        Entity human = new Entity(id);
        human.addComponent(new HumanComponent("Test", "Survivor", 30));
        human.addComponent(new HealthComponent());
        human.addComponent(new ResidenceComponent(10));
        human.addComponent(new PositionComponent(x, 55));
        human.addComponent(new OutbreakAwarenessComponent(0, "Test"));
        world.addEntity(human);
        return human;
    }
}
