package com.zsim.core.world.definitions;

import com.fasterxml.jackson.annotation.JsonProperty;

import com.zsim.core.world.terrain.TerrainType;

import java.util.Objects;

public record TerrainRegion(
        @JsonProperty(required = true) int x,
        @JsonProperty(required = true) int y,
        @JsonProperty(required = true) int width,
        @JsonProperty(required = true) int height,
        @JsonProperty(required = true) TerrainType terrain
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