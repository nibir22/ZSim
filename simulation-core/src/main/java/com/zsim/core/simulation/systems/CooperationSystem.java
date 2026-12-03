package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.*;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.skills.SkillType;
import com.zsim.core.social.FactionDiplomacy;
import com.zsim.core.social.TrustEventType;
import com.zsim.core.social.TrustModel;
import com.zsim.core.spatial.SpatialIndex;
import com.zsim.core.survival.CarryingCapacity;
import com.zsim.core.world.WorldState;

import java.util.HashMap;
import java.util.Map;

public final class CooperationSystem {

    private static final double INTERACTION_RANGE = 6;

    private static final double NEED_THRESHOLD = 60;

    private static final long SHARE_COOLDOWN = 300;
    private static final double TRADE_NEED_THRESHOLD = 30;
    private static final double TRADE_TRUST_THRESHOLD = 5;
    private static final double ALLIED_TRADE_TRUST_THRESHOLD = 4.5;
    private static final double ALLIED_HELP_BONUS = 12;
    private static final double THEFT_NEED_THRESHOLD = 85;
    private static final double THEFT_RANGE = 2;
    private static final double FIRST_AID_SKILL = 30;
    private static final double FIRST_AID_TRUST = 5.5;

    private static final long PAIR_COOLDOWN = 1800;

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    private final SpatialIndex spatial =
            new SpatialIndex(20);

    private final Map<Long, Long> nextInteraction =
            new HashMap<>();

    private record InteractionKey(
            long donorId,
            long recipientId,
            ResourceType resource
    ) {
    }

    private final Map<InteractionKey, Long> pairCooldowns =
            new HashMap<>();

    private record Assistance(
            Entity recipient,
            ResourceType resource,
            double utility
    ) {
    }

    public void update(
            WorldState world,
            long time,
            EventChronicle chronicle
    ) {

        visibility.initialize(world);
        spatial.clear();

        pairCooldowns.entrySet().removeIf(
                entry -> entry.getValue() <= time
        );

        var entities = world.getEntities();

        for (Entity human : entities) {

            if (!livingHuman(human)) {
                continue;
            }

            if (human.getComponent(TrustComponent.class)
                    .isEmpty()) {

                initializeRelationships(human);
            }

            if (human.hasComponent(
                    PositionComponent.class)) {

                spatial.insert(human);
            }
        }

        for (Entity donor : entities) {

            if (!eligibleDonor(donor)) {
                continue;
            }

            if (time < nextInteraction.getOrDefault(
                    donor.getId(), 0L)) {

                continue;
            }

            boolean treated = tryTreatNearbyInjury(world, donor, time, chronicle);
            Assistance assistance = treated ? null : chooseAssistance(donor, time);

            if (assistance != null) {

                share(
                        world, donor, assistance,
                        time, chronicle
                );
            }

            boolean acted = treated || assistance != null || tryTrade(world, donor, time, chronicle)
                    || tryTheft(world, donor, time, chronicle)
                    || tryShareSupplyTip(world, donor, time, chronicle);

            // Throttle even unsuccessful evaluations.
            nextInteraction.put(donor.getId(), time + (acted ? SHARE_COOLDOWN : 30));
        }
    }

    private boolean tryShareSupplyTip(WorldState world, Entity speaker, long time, EventChronicle chronicle) {
        var tip = speaker.getComponent(BuildingKnowledgeComponent.class)
                .map(knowledge -> knowledge.newestSupplyTip(time)).orElse(null);
        if (tip == null) {
            return false;
        }

        PositionComponent from = speaker.getComponent(PositionComponent.class).orElseThrow();
        Entity listener = spatial.findNearest(from.x(), from.y(), INTERACTION_RANGE, candidate -> {
            InventoryComponent stock = candidate.getComponent(InventoryComponent.class).orElse(null);
            return candidate != speaker && stock != null && !emergency(candidate) && visibility.canSee(speaker, candidate)
                    && tradeNeed(candidate, stock) == tip.resource()
                    && TrustModel.getTrust(speaker, candidate.getId()) >= FIRST_AID_TRUST
                    && TrustModel.getTrust(candidate, speaker.getId()) >= FIRST_AID_TRUST
                    && candidate.getComponent(BuildingKnowledgeComponent.class)
                            .map(knowledge -> knowledge.couldUseTip(tip, time)).orElse(true);
        });
        if (listener == null) {
            return false;
        }

        BuildingKnowledgeComponent knowledge = listener.getComponent(BuildingKnowledgeComponent.class).orElseGet(() -> {
            var created = new BuildingKnowledgeComponent();
            listener.addComponent(created);
            return created;
        });
        knowledge.hearSupplyTip(tip, time);
        chronicle.publish(world, time, EventCategory.SOCIAL, EventImportance.NORMAL,
                "Agent #" + speaker.getId() + " told Agent #" + listener.getId() + " about supplies found at building #"
                        + tip.buildingId() + ".", speaker.getId(), listener.getId());
        return true;
    }

    private boolean tryTreatNearbyInjury(WorldState world, Entity medic, long time, EventChronicle chronicle) {
        InventoryComponent stock = medic.getComponent(InventoryComponent.class).orElseThrow();
        HealthComponent medicHealth = medic.getComponent(HealthComponent.class).orElseThrow();
        int reserve = medicHealth.hasUntreatedWound() ? 1 : 0;
        if (stock.getAmount(ResourceType.BANDAGES) <= reserve) {
            return false;
        }

        double skill = medic.getComponent(SkillComponent.class).map(skills ->
                Math.max(skills.getLevel(SkillType.FIRST_AID), skills.getLevel(SkillType.MEDICINE))).orElse(0.0);
        if (skill < FIRST_AID_SKILL) {
            return false;
        }

        PositionComponent from = medic.getComponent(PositionComponent.class).orElseThrow();
        Entity patient = spatial.findNearest(from.x(), from.y(), INTERACTION_RANGE, candidate ->
                candidate != medic && !emergency(candidate) && visibility.canSee(medic, candidate)
                        && TrustModel.getTrust(candidate, medic.getId()) >= FIRST_AID_TRUST
                        && (closeFamily(medic, candidate.getId()) || FactionDiplomacy.areAllied(medic, candidate)
                                || TrustModel.getTrust(medic, candidate.getId()) >= FIRST_AID_TRUST)
                        && candidate.getComponent(HealthComponent.class)
                                .map(HealthComponent::hasUntreatedTrauma).orElse(false));
        if (patient == null) {
            return false;
        }

        HealthComponent health = patient.getComponent(HealthComponent.class).orElseThrow();
        EventImportance importance = health.getHealth() < 30 ? EventImportance.IMPORTANT : EventImportance.NORMAL;
        if (!health.treatTrauma(time, 0.25 + 0.5 * skill / 100)) {
            return false;
        }
        stock.remove(ResourceType.BANDAGES, 1);
        TrustModel.record(patient, medic.getId(), TrustEventType.MEDICAL_ASSISTANCE, time, "Bandaged a visible injury.");
        chronicle.publish(world, time, EventCategory.HEALTH, importance,
                "Agent #" + medic.getId() + " bandaged Agent #" + patient.getId() + "'s visible injury.",
                medic.getId(), patient.getId());
        return true;
    }

    private boolean tryTrade(WorldState world, Entity buyer, long time, EventChronicle chronicle) {
        InventoryComponent buyerStock = buyer.getComponent(InventoryComponent.class).orElseThrow();
        ResourceType wanted = tradeNeed(buyer, buyerStock);
        if (wanted == null) {
            return false;
        }

        ResourceType offered = wanted == ResourceType.FOOD ? ResourceType.WATER : ResourceType.FOOD;
        if (buyerStock.getAmount(offered) <= personalReserve(buyer, offered)
                || !tradeFits(buyer, buyerStock, offered, wanted)) {
            return false;
        }

        PositionComponent position = buyer.getComponent(PositionComponent.class).orElseThrow();
        Entity seller = spatial.findNearest(position.x(), position.y(), INTERACTION_RANGE, candidate -> {
            if (candidate == buyer || !eligibleDonor(candidate)
                    || time < nextInteraction.getOrDefault(candidate.getId(), 0L)
                    || !visibility.canSee(buyer, candidate)) {
                return false;
            }

            double minimumTrust = FactionDiplomacy.areAllied(buyer, candidate)
                    ? ALLIED_TRADE_TRUST_THRESHOLD : TRADE_TRUST_THRESHOLD;
            if (TrustModel.getTrust(buyer, candidate.getId()) < minimumTrust
                    || TrustModel.getTrust(candidate, buyer.getId()) < minimumTrust) {
                return false;
            }

            InventoryComponent stock = candidate.getComponent(InventoryComponent.class).orElseThrow();
            return tradeNeed(candidate, stock) == offered
                    && stock.getAmount(wanted) > personalReserve(candidate, wanted)
                    && tradeFits(candidate, stock, wanted, offered);
        });

        if (seller == null) {
            return false;
        }

        InventoryComponent sellerStock = seller.getComponent(InventoryComponent.class).orElseThrow();
        buyerStock.remove(offered, 1);
        sellerStock.remove(wanted, 1);
        buyerStock.add(wanted, 1);
        sellerStock.add(offered, 1);
        nextInteraction.put(seller.getId(), time + SHARE_COOLDOWN);

        TrustModel.record(buyer, seller.getId(), TrustEventType.FAIR_TRADE, time, "Completed a local barter.");
        TrustModel.record(seller, buyer.getId(), TrustEventType.FAIR_TRADE, time, "Completed a local barter.");
        chronicle.publish(world, time, EventCategory.SOCIAL, EventImportance.NORMAL,
                "Agent #" + buyer.getId() + " traded one unit of "
                        + offered.name().toLowerCase(java.util.Locale.ROOT) + " for "
                        + wanted.name().toLowerCase(java.util.Locale.ROOT)
                        + " with Agent #" + seller.getId() + ".",
                buyer.getId(), seller.getId());
        FactionDiplomacy.recordTrade(world, buyer, seller, time, chronicle);
        return true;
    }

    private boolean tryTheft(WorldState world, Entity thief, long time, EventChronicle chronicle) {
        double selfishness = personality(thief, PersonalityAttribute.SELFISHNESS);
        if (selfishness < 0.8) {
            return false;
        }

        InventoryComponent stock = thief.getComponent(InventoryComponent.class).orElseThrow();
        ResourceType wanted = tradeNeed(thief, stock);
        if (wanted == null || CarryingCapacity.unitsThatFit(thief, stock, wanted) == 0) {
            return false;
        }

        NeedsComponent needs = thief.getComponent(NeedsComponent.class).orElseThrow();
        double need = wanted == ResourceType.FOOD ? needs.getHunger() : needs.getThirst();
        if (need < THEFT_NEED_THRESHOLD) {
            return false;
        }

        PositionComponent position = thief.getComponent(PositionComponent.class).orElseThrow();
        FactionComponent group = thief.getComponent(FactionComponent.class).orElse(null);
        Entity victim = spatial.findNearest(position.x(), position.y(), THEFT_RANGE, candidate -> {
            if (candidate == thief || emergency(candidate) || !visibility.canSee(thief, candidate)
                    || closeFamily(thief, candidate.getId())
                    || TrustModel.getTrust(thief, candidate.getId()) >= TRADE_TRUST_THRESHOLD
                    || group != null && candidate.getComponent(FactionComponent.class).orElse(null) == group
                    || (need < 95 || selfishness < 0.95) && FactionDiplomacy.areAllied(thief, candidate)
                    || time < pairCooldowns.getOrDefault(new InteractionKey(thief.getId(), candidate.getId(), wanted), 0L)) {
                return false;
            }

            return candidate.getComponent(InventoryComponent.class)
                    .map(inventory -> inventory.has(wanted, 2)).orElse(false);
        });

        if (victim == null) {
            return false;
        }

        InventoryComponent otherStock = victim.getComponent(InventoryComponent.class).orElseThrow();
        stock.add(wanted, otherStock.remove(wanted, 1));
        pairCooldowns.put(new InteractionKey(thief.getId(), victim.getId(), wanted), time + PAIR_COOLDOWN);
        TrustModel.record(victim, thief.getId(), TrustEventType.THEFT, time, "Caught taking essential supplies.");
        chronicle.publish(world, time, EventCategory.SOCIAL, EventImportance.IMPORTANT,
                "Agent #" + thief.getId() + " stole one unit of "
                        + wanted.name().toLowerCase(java.util.Locale.ROOT) + " from Agent #" + victim.getId() + ".",
                thief.getId(), victim.getId());
        FactionDiplomacy.recordBetrayal(world, thief, victim, time, chronicle);
        return true;
    }

    private ResourceType tradeNeed(Entity human, InventoryComponent inventory) {
        NeedsComponent needs = human.getComponent(NeedsComponent.class).orElse(null);
        if (needs == null) {
            return null;
        }
        if (needs.getThirst() >= TRADE_NEED_THRESHOLD && inventory.getAmount(ResourceType.WATER) == 0) {
            return ResourceType.WATER;
        }
        if (needs.getHunger() >= TRADE_NEED_THRESHOLD && inventory.getAmount(ResourceType.FOOD) == 0) {
            return ResourceType.FOOD;
        }
        return null;
    }

    private boolean tradeFits(Entity human, InventoryComponent stock, ResourceType outgoing, ResourceType incoming) {
        long afterTrade = CarryingCapacity.carriedGrams(human, stock)
                - CarryingCapacity.gramsPerUnit(outgoing) + CarryingCapacity.gramsPerUnit(incoming);
        return afterTrade <= CarryingCapacity.maximumGrams(human);
    }

    private void initializeRelationships(Entity human) {

        TrustComponent trust =
                TrustModel.getOrCreate(human);

        human.getComponent(RelationshipComponent.class)
                .ifPresent(relationships -> {

                    for (var relationship :
                            relationships.getRelationships()) {

                        long id = relationship.getTargetId();

                        if (id == human.getId()) {
                            continue;
                        }

                        trust.initialize(
                                id,
                                TrustModel.initialTrust(
                                        human, id
                                )
                        );
                    }
                });
    }

    private Assistance chooseAssistance(
            Entity donor,
            long time
    ) {

        PositionComponent position = donor
                .getComponent(PositionComponent.class)
                .orElseThrow();

        InventoryComponent inventory = donor
                .getComponent(InventoryComponent.class)
                .orElseThrow();

        Assistance best = null;

        for (Entity recipient : spatial.findWithin(
                position.x(),
                position.y(),
                INTERACTION_RANGE
        )) {

            if (recipient.getId() == donor.getId()
                    || !livingHuman(recipient)
                    || emergency(recipient)) {

                continue;
            }

            if (!visibility.canSee(donor, recipient)) {
                continue;
            }

            NeedsComponent needs = recipient
                    .getComponent(NeedsComponent.class)
                    .orElse(null);

            InventoryComponent otherInventory =
                    recipient.getComponent(
                            InventoryComponent.class
                    ).orElse(null);

            if (needs == null
                    || otherInventory == null) {

                continue;
            }

            for (ResourceType resource : new ResourceType[]{
                    ResourceType.FOOD,
                    ResourceType.WATER
            }) {

                double need = resource == ResourceType.FOOD
                        ? needs.getHunger()
                        : needs.getThirst();

                // A nearby person with an unmet need
                // is treated as requesting assistance.

                if (need < NEED_THRESHOLD
                        || otherInventory.getAmount(resource) > 0
                        || CarryingCapacity.unitsThatFit(recipient, otherInventory, resource) == 0) {

                    continue;
                }

                int reserve = personalReserve(
                        donor, resource
                );

                if (inventory.getAmount(resource)
                        <= reserve) {

                    continue;
                }

                InteractionKey key = new InteractionKey(
                        donor.getId(),
                        recipient.getId(),
                        resource
                );

                if (time < pairCooldowns.getOrDefault(
                        key, 0L)) {

                    continue;
                }

                double utility = assistanceUtility(
                        donor, recipient, need
                );

                if (utility < 45) {
                    continue;
                }

                if (best == null
                        || utility > best.utility()
                        || utility == best.utility()
                            && recipient.getId()
                                < best.recipient().getId()) {

                    best = new Assistance(
                            recipient,
                            resource,
                            utility
                    );
                }
            }
        }

        return best;
    }

    private double assistanceUtility(
            Entity donor,
            Entity recipient,
            double need
    ) {

        double empathy = personality(
                donor, PersonalityAttribute.EMPATHY
        );

        double loyalty = personality(
                donor, PersonalityAttribute.LOYALTY
        );

        double selfishness = personality(
                donor, PersonalityAttribute.SELFISHNESS
        );

        double trust = TrustModel.getTrust(
                donor, recipient.getId()
        );

        double panic = donor
                .getComponent(PsychologyComponent.class)
                .map(PsychologyComponent::getPanic)
                .orElse(0.0);

        boolean family = closeFamily(
                donor, recipient.getId()
        );

        return need * 0.35
                + empathy * 25
                + trust * 2.5
                + (family ? loyalty * 20 : 0)
                + (FactionDiplomacy.areAllied(donor, recipient) ? ALLIED_HELP_BONUS : 0)
                - selfishness * 25
                - panic * 0.25;
    }

    private void share(
            WorldState world,
            Entity donor,
            Assistance assistance,
            long time,
            EventChronicle chronicle
    ) {

        Entity recipient = assistance.recipient();

        ResourceType resource = assistance.resource();

        InventoryComponent source = donor
                .getComponent(InventoryComponent.class)
                .orElseThrow();

        InventoryComponent destination = recipient
                .getComponent(InventoryComponent.class)
                .orElseThrow();

        int surplus = Math.max(
                0,
                source.getAmount(resource)
                    - personalReserve(donor, resource)
        );

        int amount = source.remove(
                resource,
                Math.min(Math.min(surplus, 2), CarryingCapacity.unitsThatFit(recipient, destination, resource))
        );

        if (amount <= 0) {
            return;
        }

        destination.add(resource, amount);

        String donorName = donor
                .getComponent(HumanComponent.class)
                .orElseThrow()
                .getFullName();

        String recipientName = recipient
                .getComponent(HumanComponent.class)
                .orElseThrow()
                .getFullName();

        TrustEventType type =
                resource == ResourceType.FOOD
                    ? TrustEventType.SHARED_FOOD
                    : TrustEventType.SHARED_WATER;

        // Receiving help increases the recipient's
        // trust in the donor, not automatically vice versa.

        var event = TrustModel.record(
                recipient,
                donor.getId(),
                type,
                time,
                "Provided essential supplies."
        );

        TrustModel.getOrCreate(donor).initialize(
                recipient.getId(),
                TrustModel.initialTrust(
                        donor, recipient.getId()
                )
        );

        chronicle.publish(
                world, time,
                EventCategory.SOCIAL,
                EventImportance.NORMAL,
                donorName + " shared "
                        + amount + " "
                        + resource.name().toLowerCase(
                                java.util.Locale.ROOT
                        )
                        + " with " + recipientName + ".",
                donor.getId(),
                recipient.getId()
        );

        chronicle.publish(
                world, time,
                EventCategory.SOCIAL,
                EventImportance.MINOR,
                String.format(
                        java.util.Locale.ROOT,
                        "Trust in %s increased from %.2f to %.2f.",
                        donorName,
                        event.previousTrust(),
                        event.newTrust()
                ),
                recipient.getId()
        );

        pairCooldowns.put(
                new InteractionKey(
                        donor.getId(),
                        recipient.getId(),
                        resource
                ),
                time + PAIR_COOLDOWN
        );

        System.out.println(
                "Agent #" + donor.getId()
                + " shared " + amount + " " + resource
                + " with Agent #" + recipient.getId()
        );
    }

    private int personalReserve(
            Entity donor,
            ResourceType resource
    ) {

        double selfishness = personality(
                donor, PersonalityAttribute.SELFISHNESS
        );

        int reserve =
                resource == ResourceType.FOOD ? 1 : 2;

        reserve += (int) Math.round(selfishness * 2);

        // Protect supplies already promised for delivery.

        int pending = donor
                .getComponent(SupplyDeliveryComponent.class)
                .map(delivery ->
                        delivery.getPending()
                            .getOrDefault(resource, 0))
                .orElse(0);

        return Math.max(reserve, pending);
    }

    private boolean eligibleDonor(Entity human) {

        if (!livingHuman(human)
                || emergency(human)
                || !human.hasComponent(
                        OutbreakAwarenessComponent.class)
                || !human.hasComponent(
                        InventoryComponent.class)
                || !human.hasComponent(
                        PositionComponent.class)) {

            return false;
        }

        return human.getComponent(HumanComponent.class)
                .map(HumanComponent::age)
                .orElse(0) >= 13;
    }

    private boolean livingHuman(Entity entity) {

        return entity.hasComponent(HumanComponent.class)
                && entity.getComponent(HealthComponent.class)
                        .map(HealthComponent::isAlive)
                        .orElse(false);
    }

    private boolean emergency(Entity human) {

        return human.getComponent(ActivityComponent.class)
                .map(activity -> activity.getCurrentActivity() == ActivityType.ISOLATING)
                .orElse(false)
                || human.getComponent(ThreatComponent.class)
                .map(ThreatComponent::isActivelyFleeing)
                .orElse(false)
                || human.getComponent(CombatComponent.class)
                    .map(CombatComponent::isFighting)
                    .orElse(false);
    }

    private boolean closeFamily(
            Entity human,
            long targetId
    ) {

        RelationshipComponent relationships = human
                .getComponent(RelationshipComponent.class)
                .orElse(null);

        if (relationships == null) {
            return false;
        }

        for (var relationship :
                relationships.getRelationships()) {

            if (relationship.getTargetId() != targetId) {
                continue;
            }

            return switch (
                    relationship.getType().name()) {

                case "PARTNER", "PARENT", "CHILD",
                     "SIBLING", "GRANDPARENT",
                     "GRANDCHILD" -> true;

                default -> false;
            };
        }

        return false;
    }

    private double personality(
            Entity human,
            PersonalityAttribute attribute
    ) {

        return human.getComponent(PersonalityComponent.class)
                .map(value -> value.get(attribute))
                .orElse(0.5);
    }
}
