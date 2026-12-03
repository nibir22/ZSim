package com.zsim.core.content;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

public record ScenarioConfig(
        @JsonProperty(required = true) String name,
        @JsonProperty(required = true) String mapFile,
        @JsonProperty(required = true) String buildingTemplatesFile,
        @JsonProperty(required = true) String lootTablesFile,
        @JsonProperty(required = true) long seed,
        @JsonProperty(required = true) int outbreakAge,
        Integer targetPopulation
) {

    public ScenarioConfig(String name, String mapFile, String buildingTemplatesFile,
                          String lootTablesFile, long seed, int outbreakAge) {
        this(name, mapFile, buildingTemplatesFile, lootTablesFile, seed, outbreakAge, null);
    }

    public ScenarioConfig {
        targetPopulation = targetPopulation == null ? 250 : targetPopulation;
        if (targetPopulation <= 0) {
            throw new IllegalArgumentException("Target population must be positive.");
        }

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
