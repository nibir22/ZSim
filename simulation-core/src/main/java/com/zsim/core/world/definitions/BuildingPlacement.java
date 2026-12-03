package com.zsim.core.world.definitions;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.zsim.core.defense.BarricadeLevel;

import java.util.Objects;

public record BuildingPlacement(
        @JsonProperty(required = true) long id,
        @JsonProperty(required = true) String templateId,
        @JsonProperty(required = true) double x,
        @JsonProperty(required = true) double y,
        BarricadeLevel staffedPerimeter
) {

    public BuildingPlacement(long id, String templateId, double x, double y) {
        this(id, templateId, x, y, null);
    }

    public BuildingPlacement {
        Objects.requireNonNull(templateId);
        if (staffedPerimeter == BarricadeLevel.NONE) {
            throw new IllegalArgumentException("A staffed perimeter must have positive durability.");
        }

        if (templateId.isBlank()) {
            throw new IllegalArgumentException(
                    "Template ID cannot be blank."
            );
        }

        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException(
                    "Invalid building position."
            );
        }
    }
}