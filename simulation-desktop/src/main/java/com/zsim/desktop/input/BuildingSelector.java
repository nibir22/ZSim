package com.zsim.desktop.input;

import com.zsim.core.components.BuildingComponent;
import com.zsim.core.components.PositionComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;

import java.util.Optional;

public final class BuildingSelector {

    public Optional<Entity> select(
            WorldState world,
            double x,
            double y
    ) {

        for (Entity entity : world.getEntities()) {

            BuildingComponent building = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            PositionComponent position = entity
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (building == null || position == null) {
                continue;
            }

            boolean inside =
                    x >= position.x()
                    && x <= position.x() + building.width()
                    && y >= position.y()
                    && y <= position.y() + building.height();

            if (inside) {
                return Optional.of(entity);
            }
        }

        return Optional.empty();
    }
}
