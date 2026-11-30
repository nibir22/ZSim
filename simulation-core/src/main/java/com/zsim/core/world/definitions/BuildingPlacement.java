package com.zsim.core.world.definitions;

import java.util.Objects;

public record BuildingPlacement(
        long id,
        String templateId,
        double x,
        double y
) {

    public BuildingPlacement {
        Objects.requireNonNull(templateId);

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