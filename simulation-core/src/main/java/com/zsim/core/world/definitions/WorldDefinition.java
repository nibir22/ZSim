package com.zsim.core.world.definitions;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

public record WorldDefinition(
        @JsonProperty(required = true) String id,
        @JsonProperty(required = true) String name,
        @JsonProperty(required = true) int width,
        @JsonProperty(required = true) int height,
        @JsonProperty(required = true) double tileSize,
        @JsonProperty(required = true) List<TerrainRegion> terrainRegions,
        @JsonProperty(required = true) List<BuildingPlacement> buildings,
        List<RoadVehiclePlacement> vehicles,
        List<FerryPlacement> ferries,
        List<EvacuationExit> evacuationExits
) {

    public WorldDefinition(String id, String name, int width, int height, double tileSize,
                           List<TerrainRegion> terrainRegions, List<BuildingPlacement> buildings) {
        this(id, name, width, height, tileSize, terrainRegions, buildings, List.of(), List.of());
    }

    public WorldDefinition(String id, String name, int width, int height, double tileSize,
                           List<TerrainRegion> terrainRegions, List<BuildingPlacement> buildings,
                           List<RoadVehiclePlacement> vehicles, List<FerryPlacement> ferries) {
        this(id, name, width, height, tileSize, terrainRegions, buildings, vehicles, ferries, List.of());
    }

    public WorldDefinition {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);

        if (id.isBlank() || name.isBlank()) {
            throw new IllegalArgumentException(
                    "World ID and name cannot be blank."
            );
        }

        if (width <= 0 || height <= 0
                || !Double.isFinite(tileSize)
                || tileSize <= 0) {
            throw new IllegalArgumentException(
                    "Invalid world dimensions."
            );
        }

        terrainRegions = List.copyOf(terrainRegions);
        buildings = List.copyOf(buildings);
        vehicles = vehicles == null ? List.of() : List.copyOf(vehicles);
        ferries = ferries == null ? List.of() : List.copyOf(ferries);
        evacuationExits = evacuationExits == null ? List.of() : List.copyOf(evacuationExits);
    }
}