package com.zsim.core.resources;

import java.util.Objects;
import java.util.Random;

public record LootEntry(
        ResourceType resourceType,
        double probability,
        int minAmount,
        int maxAmount
) {

    public LootEntry {
        Objects.requireNonNull(resourceType);

        if (!Double.isFinite(probability)
                || probability < 0
                || probability > 1) {
            throw new IllegalArgumentException(
                    "Probability must be between 0 and 1."
            );
        }

        if (minAmount < 0 || maxAmount < minAmount) {
            throw new IllegalArgumentException(
                    "Invalid resource amount range."
            );
        }
    }

    public int generateAmount(Random random) {
        Objects.requireNonNull(random);

        if (random.nextDouble() >= probability) {
            return 0;
        }

        return (int) random.nextLong(
                minAmount,
                (long) maxAmount + 1
        );
    }
}
