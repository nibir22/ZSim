package com.zsim.core.world.definitions;

import java.util.List;
import java.util.Objects;

public record WorldDefinition(
        String id,
        String name,
        int width,
        int height,
        double tileSize,
        List<TerrainRegion> terrainRegions,
        List<BuildingPlacement> buildings
) {

    public WorldDefinition {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);

        if (id.isBlank() || name.isBlank()) {
            throw new IllegalArgumentException(
                    "World ID and name cannot be blank."
            );
        }

        if (width <= 0 || height <= 0
                || !Double.isFinite(tileSize)
                || tileSize <= 0) {
            throw new IllegalArgumentException(
                    "Invalid world dimensions."
            );
        }

        terrainRegions = List.copyOf(terrainRegions);
        buildings = List.copyOf(buildings);
    }
}