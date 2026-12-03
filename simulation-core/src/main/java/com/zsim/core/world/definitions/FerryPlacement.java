package com.zsim.core.world.definitions;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FerryPlacement(
        @JsonProperty(required = true) long id,
        @JsonProperty(required = true) int mainlandX,
        @JsonProperty(required = true) int mainlandY,
        @JsonProperty(required = true) int islandX,
        @JsonProperty(required = true) int islandY
) {
    public FerryPlacement {
        if (id < 0 || mainlandX < 0 || mainlandY < 0 || islandX < 0 || islandY < 0) {
            throw new IllegalArgumentException("Invalid ferry placement.");
        }
    }
}
