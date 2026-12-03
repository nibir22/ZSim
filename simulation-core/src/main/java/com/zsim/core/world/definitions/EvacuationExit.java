package com.zsim.core.world.definitions;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.zsim.core.components.PositionComponent;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;

import java.util.Objects;

public record EvacuationExit(
        @JsonProperty(required = true) String name,
        @JsonProperty(required = true) int tileX,
        @JsonProperty(required = true) int tileY
) {
    public EvacuationExit {
        if (Objects.requireNonNull(name).isBlank() || tileX < 0 || tileY < 0) {
            throw new IllegalArgumentException("Invalid evacuation exit.");
        }
    }

    public void validate(TileMap map) {
        if (!map.isInside(tileX, tileY) || map.getTerrain(tileX, tileY) != TerrainType.ROAD
                || tileX != 0 && tileX != map.getWidth() - 1 && tileY != 0 && tileY != map.getHeight() - 1) {
            throw new IllegalArgumentException("Evacuation exits must be on roads at the edge of the map: " + name);
        }
    }

    public GridPoint tile() {
        return new GridPoint(tileX, tileY);
    }

    public PositionComponent position(TileMap map) {
        return new PositionComponent((tileX + 0.5) * map.getTileSize(), (tileY + 0.5) * map.getTileSize());
    }
}
