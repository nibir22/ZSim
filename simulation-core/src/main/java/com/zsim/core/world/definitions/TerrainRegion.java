package com.zsim.core.world.definitions;

import com.zsim.core.world.terrain.TerrainType;

import java.util.Objects;

public record TerrainRegion(
        int x,
        int y,
        int width,
        int height,
        TerrainType terrain
) {

    public TerrainRegion {
        Objects.requireNonNull(terrain);

        if (x < 0 || y < 0 || width <= 0 || height <= 0) {
            throw new IllegalArgumentException(
                    "Invalid terrain region."
            );
        }
    }
}