package com.zsim.core.world.terrain;

public enum TerrainType {

    GRASS(true, 1.0),
    ROAD(true, 1.0),
    DIRT(true, 0.9),
    FOREST(true, 0.65),
    FARMLAND(true, 0.8),
    SAND(true, 0.75),
    WATER(false, 0.0);

    private final boolean walkable;
    private final double movementMultiplier;

    TerrainType(
            boolean walkable,
            double movementMultiplier
    ) {
        this.walkable = walkable;
        this.movementMultiplier = movementMultiplier;
    }

    public boolean isWalkable() {
        return walkable;
    }

    public double getMovementMultiplier() {
        return movementMultiplier;
    }
}
