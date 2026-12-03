package com.zsim.core.social;

import com.zsim.core.components.FactionComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.world.WorldState;

public final class FactionDiplomacy {

    private static final int TRADES_TO_ALLY = 2;
    private static final double REPRESENTATIVE_TRUST = 6.5;

    private FactionDiplomacy() {
    }

    public static boolean areAllied(Entity first, Entity second) {
        FactionComponent group = activeGroup(first);
        FactionComponent other = activeGroup(second);
        return group != null && other != null && group.isAlliedWith(other.getId())
                && other.isAlliedWith(group.getId());
    }

    public static void recordTrade(WorldState world, Entity first, Entity second, long time, EventChronicle chronicle) {
        FactionComponent group = representedGroup(first);
        FactionComponent other = representedGroup(second);
        if (group == null || other == null || group == other || group.isAlliedWith(other.getId())) {
            return;
        }

        int completed = group.recordTradeWith(other.getId());
        other.recordTradeWith(group.getId());
        if (completed < TRADES_TO_ALLY
                || TrustModel.getTrust(first, second.getId()) < REPRESENTATIVE_TRUST
                || TrustModel.getTrust(second, first.getId()) < REPRESENTATIVE_TRUST) {
            return;
        }

        group.allyWith(other.getId());
        other.allyWith(group.getId());
        chronicle.publish(world, time, EventCategory.FACTION, EventImportance.IMPORTANT,
                "Shelter groups #" + group.getId() + " and #" + other.getId()
                        + " formed an alliance after trading supplies.",
                first.getId(), second.getId());
    }

    public static void recordBetrayal(
            WorldState world, Entity thief, Entity victim, long time, EventChronicle chronicle
    ) {
        FactionComponent group = representedGroup(thief);
        FactionComponent other = representedGroup(victim);
        if (group == null || other == null || !areAllied(thief, victim)) {
            return;
        }

        group.endAllianceWith(other.getId());
        other.endAllianceWith(group.getId());
        chronicle.publish(world, time, EventCategory.FACTION, EventImportance.IMPORTANT,
                "The alliance between shelter groups #" + group.getId() + " and #" + other.getId()
                        + " broke when one leader stole supplies from the other.",
                thief.getId(), victim.getId());
    }

    private static FactionComponent representedGroup(Entity human) {
        FactionComponent faction = activeGroup(human);
        return faction != null && faction.getLeaderId() == human.getId() ? faction : null;
    }

    private static FactionComponent activeGroup(Entity human) {
        FactionComponent faction = human.getComponent(FactionComponent.class).orElse(null);
        return faction != null && faction.isActiveMember(human.getId()) ? faction : null;
    }
}
