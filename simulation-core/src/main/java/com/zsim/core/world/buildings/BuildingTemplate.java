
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
        LootTable lootTable,
        boolean well,
        int residentialUnits,
        boolean generator,
        boolean rainCatchment
) {

    public BuildingTemplate(String id, String name, BuildingType type, double width, double height,
                            int residentialCapacity, int workplaceCapacity, LootTable lootTable) {
        this(id, name, type, width, height, residentialCapacity, workplaceCapacity, lootTable, false);
    }

    public BuildingTemplate(String id, String name, BuildingType type, double width, double height,
                            int residentialCapacity, int workplaceCapacity, LootTable lootTable, boolean well) {
        this(id, name, type, width, height, residentialCapacity, workplaceCapacity, lootTable, well, 1);
    }

    public BuildingTemplate(String id, String name, BuildingType type, double width, double height,
                            int residentialCapacity, int workplaceCapacity, LootTable lootTable, boolean well,
                            int residentialUnits) {
        this(id, name, type, width, height, residentialCapacity, workplaceCapacity, lootTable, well,
                residentialUnits, false, false);
    }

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

        if (residentialUnits < 1 || residentialUnits > Math.max(1, residentialCapacity)) {
            throw new IllegalArgumentException("Invalid residential unit count.");
        }
    }
}
