package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.skills.SkillType;
import com.zsim.core.social.TrustModel;
import com.zsim.core.spatial.SpatialIndex;
import com.zsim.core.survival.SupplyAssessment;
import com.zsim.core.world.WorldState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FactionSystem {

    private static final double FORMATION_TRUST = 6.0;
    private static final double TALK_RANGE = 12;
    private static final int CAPACITY = 8;
    private static final long SUPPLY_RUN_GRACE = 2 * 3600;

    private final BuildingVisibility visibility = new BuildingVisibility();
    private final SpatialIndex present = new SpatialIndex(24);
    private long nextId = 1;

    public void update(WorldState world, List<Entity> humans, long time, EventChronicle chronicle) {
        visibility.initialize(world);
        present.clear();

        Map<FactionComponent, List<Entity>> groupsAtHome = new LinkedHashMap<>();
        for (Entity human : humans) {
            long shelter = atPreferredShelter(human);
            if (shelter < 0) {
                continue;
            }

            present.insert(human);
            FactionComponent group = human.getComponent(FactionComponent.class).orElse(null);
            if (group != null && group.getShelterId() == shelter && group.isActiveMember(human.getId())) {
                groupsAtHome.computeIfAbsent(group, ignored -> new ArrayList<>()).add(human);
            }
        }

        groupsAtHome.forEach((faction, members) -> {
            updateMembership(world, time, chronicle, faction, members);
            assignSupplyRunner(world, time, chronicle, faction, members);
        });

        for (Entity human : humans) {
            long shelter = atPreferredShelter(human);
            if (shelter < 0 || human.hasComponent(FactionComponent.class)) {
                continue;
            }

            PositionComponent position = human.getComponent(PositionComponent.class).orElseThrow();
            Entity contact = present.findNearest(position.x(), position.y(), TALK_RANGE,
                    candidate -> canMeet(human, candidate, shelter));

            if (contact == null) {
                continue;
            }

            FactionComponent faction = contact.getComponent(FactionComponent.class).orElse(null);
            if (faction == null) {
                double humanLeadership = leadership(human);
                double contactLeadership = leadership(contact);
                long leaderId = humanLeadership > contactLeadership
                        || humanLeadership == contactLeadership && human.getId() < contact.getId()
                        ? human.getId() : contact.getId();
                Entity leader = leaderId == human.getId() ? human : contact;
                faction = new FactionComponent(nextId++, shelter, time, leaderId, foundingRule(leader));
                join(faction, contact);
                join(faction, human);
                chronicle.publish(world, time, EventCategory.FACTION, EventImportance.IMPORTANT,
                        "Shelter group #" + faction.getId() + " formed at building #" + shelter + ".",
                        human.getId(), contact.getId());
            } else {
                join(faction, human);
                chronicle.publish(world, time, EventCategory.FACTION, EventImportance.NORMAL,
                        "Agent #" + human.getId() + " joined shelter group #" + faction.getId() + ".",
                        human.getId(), contact.getId());
            }
        }
    }

    private boolean canMeet(Entity human, Entity candidate, long shelter) {
        if (human == candidate || atPreferredShelter(candidate) != shelter) {
            return false;
        }

        FactionComponent faction = candidate.getComponent(FactionComponent.class).orElse(null);
        if (faction != null && (faction.getShelterId() != shelter
                || faction.getActiveMemberCount() >= CAPACITY
                || faction.getLeaderId() != candidate.getId())) {
            return false;
        }

        if (!knows(human, candidate.getId()) || !knows(candidate, human.getId())) {
            return false;
        }

        double mutualTrust = Math.min(TrustModel.getTrust(human, candidate.getId()),
                TrustModel.getTrust(candidate, human.getId()));
        if (faction == null) {
            return mutualTrust >= FORMATION_TRUST;
        }

        return switch (faction.getAdmissionRule()) {
            case MUTUAL_TRUST -> mutualTrust >= 6.5;
            case CLOSE_TIES -> mutualTrust >= 7.5;
            case SKILLS_OR_SUPPLIES -> mutualTrust >= 5.5 && canContribute(human);
        };
    }

    private FactionComponent.AdmissionRule foundingRule(Entity leader) {
        PersonalityComponent personality = leader.getComponent(PersonalityComponent.class).orElse(null);
        if (personality == null) {
            return FactionComponent.AdmissionRule.MUTUAL_TRUST;
        }
        if (personality.get(PersonalityAttribute.CAUTIOUSNESS) >= 0.75) {
            return FactionComponent.AdmissionRule.CLOSE_TIES;
        }
        if (personality.get(PersonalityAttribute.DISCIPLINE) >= 0.70
                && personality.get(PersonalityAttribute.SELFISHNESS) >= 0.50) {
            return FactionComponent.AdmissionRule.SKILLS_OR_SUPPLIES;
        }
        return FactionComponent.AdmissionRule.MUTUAL_TRUST;
    }

    private boolean canContribute(Entity applicant) {
        boolean usefulSkill = applicant.getComponent(SkillComponent.class)
                .map(skills -> skills.getLevel(SkillType.MEDICINE) >= 60
                        || skills.getLevel(SkillType.CONSTRUCTION) >= 60
                        || skills.getLevel(SkillType.AGRICULTURE) >= 60
                        || skills.getLevel(SkillType.LOGISTICS) >= 60).orElse(false);
        return usefulSkill || applicant.getComponent(InventoryComponent.class)
                .map(inventory -> inventory.has(ResourceType.FOOD, 4)
                        || inventory.has(ResourceType.WATER, 6)).orElse(false);
    }

    private boolean knows(Entity human, long otherId) {
        return human.getComponent(RelationshipComponent.class)
                .map(relationships -> relationships.knows(otherId)).orElse(false)
                || human.getComponent(TrustComponent.class).map(trust -> trust.knows(otherId)).orElse(false);
    }

    private void updateMembership(WorldState world, long time, EventChronicle chronicle,
                                  FactionComponent faction, List<Entity> presentMembers) {
        for (long memberId : faction.getActiveMembers()) {
            Entity member = world.getEntity(memberId).orElse(null);
            if (member == null || alive(member)) {
                continue;
            }

            PositionComponent body = member.getComponent(PositionComponent.class).orElse(null);
            if (body == null) {
                continue;
            }

            for (Entity observer : presentMembers) {
                PositionComponent from = observer.getComponent(PositionComponent.class).orElseThrow();
                if (Math.hypot(body.x() - from.x(), body.y() - from.y()) <= TALK_RANGE
                        && visibility.canSee(from.x(), from.y(), body.x(), body.y())
                        && faction.confirmMemberDeath(memberId)) {
                    chronicle.publish(world, time, EventCategory.FACTION, EventImportance.NORMAL,
                            "Shelter group #" + faction.getId() + " learned that Agent #" + memberId + " died.",
                            observer.getId(), memberId);
                    break;
                }
            }
        }

        long formerLeader = faction.getLeaderId();
        if (faction.isActiveMember(formerLeader)) {
            return;
        }
        Entity successor = presentMembers.stream()
                .min(Comparator.comparingDouble(this::leadership).reversed().thenComparingLong(Entity::getId))
                .orElseThrow();
        faction.setLeaderId(successor.getId());
        chronicle.publish(world, time, EventCategory.FACTION, EventImportance.IMPORTANT,
                "Agent #" + successor.getId() + " took over shelter group #" + faction.getId() + ".",
                successor.getId(), formerLeader);
    }

    private void assignSupplyRunner(WorldState world, long time, EventChronicle chronicle,
                                    FactionComponent group, List<Entity> members) {
        InventoryComponent stock = world.getEntity(group.getShelterId())
                .flatMap(site -> site.getComponent(InventoryComponent.class)).orElse(null);
        if (stock == null) {
            return;
        }

        long current = group.getSupplyRunnerId();
        boolean currentAtShelter = members.stream().anyMatch(member -> member.getId() == current);
        boolean awaitingReturn = group.isActiveMember(current) && !currentAtShelter
                && time - group.getSupplyRunnerLastAtShelter() < SUPPLY_RUN_GRACE;
        if (awaitingReturn) {
            return;
        }

        int residents = group.getActiveMemberCount();
        boolean shortage = !stock.has(ResourceType.FOOD, (int) Math.ceil(residents * SupplyAssessment.FOOD_PER_DAY))
                || !stock.has(ResourceType.WATER, (int) Math.ceil(residents * SupplyAssessment.WATER_PER_DAY));
        if (!shortage) {
            group.assignSupplyRunner(-1, time);
            return;
        }
        if (currentAtShelter) {
            group.assignSupplyRunner(current, time);
            return;
        }

        Entity runner = members.stream().min(Comparator.comparingDouble(this::scavengingSkill)
                .reversed().thenComparingLong(Entity::getId)).orElseThrow();
        group.assignSupplyRunner(runner.getId(), time);
        chronicle.publish(world, time, EventCategory.FACTION, EventImportance.NORMAL,
                "Agent #" + runner.getId() + " took charge of finding supplies for shelter group #"
                        + group.getId() + ".", runner.getId());
    }

    private double scavengingSkill(Entity human) {
        return human.getComponent(SkillComponent.class).map(skills ->
                skills.getLevel(SkillType.SCAVENGING) + 0.5 * skills.getLevel(SkillType.LOGISTICS)).orElse(0.0);
    }

    private boolean alive(Entity human) {
        return human.getComponent(HealthComponent.class).map(HealthComponent::isAlive).orElse(false);
    }

    private long atPreferredShelter(Entity human) {
        if (!alive(human)
                || !human.hasComponent(OutbreakAwarenessComponent.class)
                || human.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(0) < 13
                || human.getComponent(ActivityComponent.class)
                        .map(activity -> activity.getCurrentActivity() == ActivityType.ISOLATING
                                || activity.getCurrentActivity() == ActivityType.FLEEING
                                || activity.getCurrentActivity() == ActivityType.FIGHTING).orElse(false)) {
            return -1;
        }

        PositionComponent position = human.getComponent(PositionComponent.class).orElse(null);
        ResidenceComponent residence = human.getComponent(ResidenceComponent.class).orElse(null);
        if (position == null || residence == null) {
            return -1;
        }

        long shelter = residence.getPreferredShelterId().orElse(-1);
        return shelter >= 0 && visibility.buildingAt(position.x(), position.y()) == shelter ? shelter : -1;
    }

    private void join(FactionComponent faction, Entity human) {
        faction.addMember(human.getId());
        human.addComponent(faction);
    }

    private double leadership(Entity human) {
        return human.getComponent(SkillComponent.class).map(skills -> skills.getLevel(SkillType.LEADERSHIP))
                .orElse(0.0);
    }
}
