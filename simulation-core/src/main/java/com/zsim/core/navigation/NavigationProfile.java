package com.zsim.core.navigation;

import com.zsim.core.world.terrain.TerrainType;

public enum NavigationProfile {

    STANDARD,
    CIVILIAN,
    SURVIVOR,
    FLEEING,
    ZOMBIE;

    public double cost(TerrainType terrain) {

        if (!terrain.isWalkable()) {
            return Double.POSITIVE_INFINITY;
        }

        double preference = switch (this) {

            case STANDARD, FLEEING, ZOMBIE -> 1.0;

            case CIVILIAN -> switch (terrain) {

                case ROAD -> 1.0;
                case DIRT -> 1.2;
                case GRASS -> 2.2;
                case FARMLAND -> 2.5;
                case SAND -> 2.5;
                case FOREST -> 3.5;
                case WATER -> Double.POSITIVE_INFINITY;
            };

            case SURVIVOR -> switch (terrain) {

                case ROAD -> 1.0;
                case DIRT -> 1.15;
                case GRASS -> 1.5;
                case FARMLAND -> 1.6;
                case SAND -> 1.8;
                case FOREST -> 2.5;
                case WATER -> Double.POSITIVE_INFINITY;
            };
        };

        return preference
                / terrain.getMovementMultiplier();
    }
}
