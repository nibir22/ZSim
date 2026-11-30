
package com.zsim.core.world.buildings;

import com.zsim.core.resources.LootTable;

import java.util.Objects;

public record BuildingTemplate(
        String id,
        String name,
        BuildingType type,
        double width,
        double height,
        int residentialCapacity,
        int workplaceCapacity,
        LootTable lootTable
) {

    public BuildingTemplate {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(type);
        Objects.requireNonNull(lootTable);

        if (id.isBlank() || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Building ID and name cannot be blank."
            );
        }

        if (!Double.isFinite(width)
                || !Double.isFinite(height)
                || width <= 0
                || height <= 0) {
            throw new IllegalArgumentException(
                    "Invalid building dimensions."
            );
        }

        if (residentialCapacity < 0
                || workplaceCapacity < 0) {
            throw new IllegalArgumentException(
                    "Building capacity cannot be negative."
            );
        }
    }
}
