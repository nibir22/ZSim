package com.zsim.core.components;

import java.util.Objects;

public record DeathComponent(
        long simulationTime,
        String cause
) implements Component {

    public DeathComponent {

        if (simulationTime < 0) {
            throw new IllegalArgumentException(
                    "Death time cannot be negative."
            );
        }

        Objects.requireNonNull(cause);

        if (cause.isBlank()) {
            throw new IllegalArgumentException(
                    "Death cause cannot be empty."
            );
        }
    }
}
