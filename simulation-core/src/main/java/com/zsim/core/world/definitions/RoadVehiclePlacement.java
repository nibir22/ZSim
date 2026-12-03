package com.zsim.core.world.definitions;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RoadVehiclePlacement(
        @JsonProperty(required = true) long id,
        @JsonProperty(required = true) int tileX,
        @JsonProperty(required = true) int tileY,
        @JsonProperty(required = true) double range,
        Double condition
) {
    public RoadVehiclePlacement(long id, int tileX, int tileY, double range) {
        this(id, tileX, tileY, range, null);
    }

    public RoadVehiclePlacement {
        if (id < 0 || tileX < 0 || tileY < 0 || !Double.isFinite(range) || range < 0) {
            throw new IllegalArgumentException("Invalid vehicle placement.");
        }
        if (condition != null && (!Double.isFinite(condition) || condition < 0 || condition > 100)) {
            throw new IllegalArgumentException("Invalid vehicle condition.");
        }
    }
}
