package com.zsim.desktop.input;

import com.zsim.core.components.PositionComponent;
import com.zsim.core.entities.Entity;

import java.util.List;
import java.util.Optional;

public final class AgentSelector {

    public Optional<Entity> select(
            List<Entity> humans,
            double x,
            double y,
            double radius
    ) {

        Entity closest = null;

        double closestDistance = radius * radius;

        for (Entity human : humans) {

            PositionComponent position = human
                    .getComponent(PositionComponent.class)
                    .orElseThrow();

            double dx = x - position.x();
            double dy = y - position.y();

            double distance = dx * dx + dy * dy;

            if (distance <= closestDistance) {
                closestDistance = distance;
                closest = human;
            }
        }

        return Optional.ofNullable(closest);
    }
}
