
package com.zsim.core.world.buildings;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;

import java.util.Objects;
import java.util.Random;

public final class BuildingFactory {

    private final SeedManager seedManager;

    public BuildingFactory(SeedManager seedManager) {
        this.seedManager = Objects.requireNonNull(seedManager);
    }

    public Entity create(
            long entityId,
            BuildingTemplate template,
            double x,
            double y
    ) {
        Objects.requireNonNull(template);

        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException(
                    "Building position must be finite."
            );
        }

        Entity entity = new Entity(entityId);

        entity.addComponent(
                new PositionComponent(x, y)
        );

        entity.addComponent(
                new BuildingComponent(
                        template.id(),
                        template.name(),
                        template.width(),
                        template.height()
                )
        );

        entity.addComponent(
                new StructuralIntegrityComponent(100)
        );

        entity.addComponent(
                new FortificationComponent(false, false)
        );

        entity.addComponent(new WaterSupplyComponent(true, template.well()));
        if (template.generator()) {
            entity.addComponent(new BuildingPowerComponent());
        }

        if (template.rainCatchment()) {
            entity.addComponent(new RainCatchmentComponent());
        }
        if (template.type() == BuildingType.FARM) {
            entity.addComponent(new FarmComponent());
        }

        Random resourceRandom = seedManager.createRandom(
                "resources/building/" + entityId
        );

        entity.addComponent(
                template.lootTable().generate(resourceRandom)
        );

        return entity;
    }
}
