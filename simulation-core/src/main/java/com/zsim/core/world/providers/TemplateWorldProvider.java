package com.zsim.core.world.providers;

import com.zsim.core.world.definitions.BuildingPlacement;
import com.zsim.core.world.definitions.TerrainRegion;
import com.zsim.core.world.definitions.WorldDefinition;
import com.zsim.core.world.terrain.TerrainType;

import java.util.ArrayList;
import java.util.List;

public final class TemplateWorldProvider implements WorldProvider {

    @Override
    public WorldDefinition createWorld() {

        List<TerrainRegion> terrain = List.of(

                // Forests
                new TerrainRegion(
                        0, 0, 20, 35,
                        TerrainType.FOREST
                ),

                new TerrainRegion(
                        0, 70, 30, 30,
                        TerrainType.FOREST
                ),

                // Lake
                new TerrainRegion(
                        75, 55, 25, 45,
                        TerrainType.WATER
                ),

                // Island
                new TerrainRegion(
                        85, 70, 8, 10,
                        TerrainType.GRASS
                ),

                // Farmland
                new TerrainRegion(
                        5, 40, 20, 20,
                        TerrainType.FARMLAND
                ),

                // Main roads
                new TerrainRegion(
                        0, 48, 100, 2,
                        TerrainType.ROAD
                ),

                new TerrainRegion(
                        48, 0, 2, 100,
                        TerrainType.ROAD
                ),

                // Residential streets
                new TerrainRegion(
                        30, 15, 2, 30,
                        TerrainType.ROAD
                ),

                new TerrainRegion(
                        65, 15, 2, 30,
                        TerrainType.ROAD
                ),

                new TerrainRegion(
                        30, 30, 37, 2,
                        TerrainType.ROAD
                )
        );

        List<BuildingPlacement> buildings =
                new ArrayList<>();

        long id = 1;

        // Residential neighbourhoods
        for (int row = 0; row < 8; row++) {

            for (int column = 0; column < 5; column++) {

                buildings.add(new BuildingPlacement(
                        id++,
                        "house_small",
                        340 + column * 25,
                        120 + row * 20
                ));

                buildings.add(new BuildingPlacement(
                        id++,
                        "house_small",
                        510 + column * 25,
                        120 + row * 20
                ));
            }
        }

        // Important locations
        buildings.add(new BuildingPlacement(
                id++, "hospital_medium", 550, 550
        ));

        buildings.add(new BuildingPlacement(
                id++, "pharmacy_small", 400, 550
        ));

        buildings.add(new BuildingPlacement(
                id++, "police_station", 350, 650
        ));

        buildings.add(new BuildingPlacement(
                id++, "warehouse_large", 550, 100
        ));

        buildings.add(new BuildingPlacement(
                id++, "farm_small", 100, 420
        ));

        return new WorldDefinition(
                "harlow_test_v1",
                "Harlow County - Test Map",
                100,
                100,
                10.0,
                terrain,
                buildings
        );
    }
}