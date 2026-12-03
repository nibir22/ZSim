package com.zsim.core.world;

import com.zsim.core.components.FortificationComponent;
import com.zsim.core.components.LakeFerry;
import com.zsim.core.components.PositionComponent;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.components.RoadVehicle;
import com.zsim.core.components.StructuralIntegrityComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.world.buildings.*;
import com.zsim.core.world.definitions.*;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;

import java.util.Objects;

public final class WorldInitializer {

    private final BuildingTemplateRegistry registry;

    public WorldInitializer(BuildingTemplateRegistry registry) {
        this.registry = Objects.requireNonNull(registry);
    }

    public WorldState initialize(
            WorldDefinition definition,
            long seed
    ) {
        return initialize(definition, seed, 0);
    }

    public WorldState initialize(
            WorldDefinition definition,
            long seed,
            int outbreakAge
    ) {

        if (outbreakAge < 0) {
            throw new IllegalArgumentException(
                    "Outbreak age cannot be negative."
            );
        }

        TileMap tileMap = new TileMap(
                definition.width(),
                definition.height(),
                definition.tileSize()
        );

        for (TerrainRegion region : definition.terrainRegions()) {

            if ((long) region.x() + region.width() > tileMap.getWidth()
                    || (long) region.y() + region.height() > tileMap.getHeight()) {

                throw new IllegalArgumentException(
                        "Terrain region exceeds world boundaries."
                );
            }

            for (int y = region.y();
                 y < region.y() + region.height(); y++) {

                for (int x = region.x();
                     x < region.x() + region.width(); x++) {

                    tileMap.setTerrain(
                            x, y, region.terrain()
                    );
                }
            }
        }

        WorldState world = new WorldState(
                definition.name(),
                seed,
                tileMap,
                definition.evacuationExits()
        );

        SeedManager seedManager =
                new SeedManager(seed);

        BuildingFactory factory =
                new BuildingFactory(seedManager);

        BuildingStateGenerator stateGenerator =
                new BuildingStateGenerator(seedManager);

        for (BuildingPlacement placement : definition.buildings()) {

            BuildingTemplate template =
                    registry.get(placement.templateId());

            if (placement.x() < 0 || placement.y() < 0
                    || placement.x() + template.width() > tileMap.getWorldWidth()
                    || placement.y() + template.height() > tileMap.getWorldHeight()) {

                throw new IllegalArgumentException(
                        "Building exceeds world boundaries: "
                                + placement.id()
                );
            }

            Entity building = factory.create(
                    placement.id(),
                    template,
                    placement.x(),
                    placement.y()
            );

            stateGenerator.generate(
                    building,
                    template,
                    outbreakAge
            );

            if (placement.staffedPerimeter() != null
                    && !building.getComponent(StructuralIntegrityComponent.class).orElseThrow().isDestroyed()) {
                building.getComponent(FortificationComponent.class).orElseThrow()
                        .establishStaffedPerimeter(placement.staffedPerimeter());
            }
            world.addEntity(building);
        }

        for (RoadVehiclePlacement placement : definition.vehicles()) {
            int x = placement.tileX();
            int y = placement.tileY();
            if (!tileMap.isInside(x, y) || tileMap.getTerrain(x, y) != TerrainType.ROAD) {
                throw new IllegalArgumentException("Road vehicle must start on a road: " + placement.id());
            }

            var vehicle = new Entity(placement.id());
            vehicle.addComponent(new PositionComponent(
                    (x + 0.5) * tileMap.getTileSize(), (y + 0.5) * tileMap.getTileSize()));
            vehicle.addComponent(placement.condition() == null ? new RoadVehicle(placement.range())
                    : new RoadVehicle(placement.range(), placement.condition()));
            world.addEntity(vehicle);
        }

        for (FerryPlacement placement : definition.ferries()) {
            var route = new LakeFerry(new GridPoint(placement.mainlandX(), placement.mainlandY()),
                    new GridPoint(placement.islandX(), placement.islandY()));
            route.validate(tileMap);
            var ferry = new Entity(placement.id());
            ferry.addComponent(route);
            ferry.addComponent(LakeFerry.center(tileMap, route.mainland()));
            world.addEntity(ferry);
        }

        return world;
    }
}
