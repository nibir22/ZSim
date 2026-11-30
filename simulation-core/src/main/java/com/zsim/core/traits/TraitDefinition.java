package com.zsim.core.traits;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

public record TraitDefinition(
        String id,
        String name,
        String description,
        double probability,
        int minimumAge,
        Set<String> incompatibleTraits,
        Map<TraitModifier, Double> modifiers
) {

    public TraitDefinition {

        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(description);

        if (id.isBlank() || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Trait ID and name cannot be blank."
            );
        }

        if (!Double.isFinite(probability)
                || probability < 0
                || probability > 1) {

            throw new IllegalArgumentException(
                    "Invalid trait probability."
            );
        }

        if (minimumAge < 0) {
            throw new IllegalArgumentException(
                    "Minimum age cannot be negative."
            );
        }

        incompatibleTraits = Set.copyOf(incompatibleTraits);
        modifiers = Map.copyOf(modifiers);

        if (incompatibleTraits.contains(id)) {
            throw new IllegalArgumentException(
                    "A trait cannot conflict with itself."
            );
        }

        for (double value : modifiers.values()) {

            if (!Double.isFinite(value) || value <= 0) {
                throw new IllegalArgumentException(
                        "Trait modifiers must be positive."
                );
            }
        }
    }
}
