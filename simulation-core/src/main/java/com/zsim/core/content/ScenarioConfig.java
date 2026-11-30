package com.zsim.core.content;

import java.util.Objects;

public record ScenarioConfig(
        String name,
        String mapFile,
        String buildingTemplatesFile,
        String lootTablesFile,
        long seed,
        int outbreakAge
) {

    public ScenarioConfig {
        Objects.requireNonNull(name);
        Objects.requireNonNull(mapFile);
        Objects.requireNonNull(buildingTemplatesFile);
        Objects.requireNonNull(lootTablesFile);

        if (name.isBlank()
                || mapFile.isBlank()
                || buildingTemplatesFile.isBlank()
                || lootTablesFile.isBlank()) {

            throw new IllegalArgumentException(
                    "Scenario configuration cannot contain blank values."
            );
        }

        if (outbreakAge < 0) {
            throw new IllegalArgumentException(
                    "Outbreak age cannot be negative."
            );
        }
    }
}
