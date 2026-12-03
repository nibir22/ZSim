package com.zsim.core.residence;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.buildings.BuildingTemplateRegistry;

public final class BuildingOccupancyInitializer {

    private final BuildingTemplateRegistry registry;

    public BuildingOccupancyInitializer(
            BuildingTemplateRegistry registry
    ) {
        this.registry = registry;
    }

    public void initialize(WorldState world) {

        for (Entity entity : world.getEntities()) {

            BuildingComponent building = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            if (building == null
                    || entity.hasComponent(
                            BuildingOccupancyComponent.class
                    )) {

                continue;
            }

            var template = registry.get(
                    building.templateId()
            );

            int residentialCapacity =
                    template.residentialCapacity();

            double area =
                    building.width() * building.height();

            int shelterCapacity = Math.max(
                    residentialCapacity,
                    (int) Math.floor(area / 15.0)
            );

            entity.addComponent(
                    new BuildingOccupancyComponent(
                            residentialCapacity,
                            shelterCapacity
                    )
            );
        }
    }
}
