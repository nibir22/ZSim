package com.zsim.core.social;

import com.zsim.core.components.BuildingComponent;
import com.zsim.core.components.FactionComponent;
import com.zsim.core.components.PositionComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;

public final class FactionPolicy {

    private static final double QUIET_DISTANCE = 35;

    private FactionPolicy() {
    }

    public static boolean keepsQuietAt(WorldState world, Entity member, double x, double y) {
        FactionComponent group = member.getComponent(FactionComponent.class).orElse(null);
        if (world == null || group == null || !group.hasQuietPerimeter() || !group.isActiveMember(member.getId())) {
            return false;
        }
        Entity shelter = world.getEntity(group.getShelterId()).orElse(null);
        if (shelter == null) {
            return false;
        }

        BuildingComponent footprint = shelter.getComponent(BuildingComponent.class).orElse(null);
        PositionComponent origin = shelter.getComponent(PositionComponent.class).orElse(null);
        if (footprint == null || origin == null) {
            return false;
        }

        double dx = Math.max(0, Math.max(origin.x() - x, x - origin.x() - footprint.width()));
        double dy = Math.max(0, Math.max(origin.y() - y, y - origin.y() - footprint.height()));
        return dx * dx + dy * dy <= QUIET_DISTANCE * QUIET_DISTANCE;
    }
}
