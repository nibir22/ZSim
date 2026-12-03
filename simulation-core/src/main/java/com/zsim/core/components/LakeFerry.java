package com.zsim.core.components;

import com.zsim.core.navigation.GridPoint;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;

public record LakeFerry(GridPoint mainland, GridPoint island) implements Component {

    public LakeFerry {
        if (mainland.equals(island) || (mainland.x() != island.x() && mainland.y() != island.y())) {
            throw new IllegalArgumentException("Ferry landings must be distinct and aligned.");
        }
    }

    public void validate(TileMap map) {
        if (!isLanding(map, mainland) || !isLanding(map, island)
                || map.areConnected(mainland.x(), mainland.y(), island.x(), island.y())) {
            throw new IllegalArgumentException("Ferry landings must be on separate land masses.");
        }

        int dx = Integer.compare(island.x(), mainland.x());
        int dy = Integer.compare(island.y(), mainland.y());
        int x = mainland.x() + dx;
        int y = mainland.y() + dy;
        while (x != island.x() || y != island.y()) {
            if (map.getTerrain(x, y) != TerrainType.WATER) {
                throw new IllegalArgumentException("Water must separate the ferry landings.");
            }
            x += dx;
            y += dy;
        }
    }

    private boolean isLanding(TileMap map, GridPoint tile) {
        return map.isInside(tile.x(), tile.y()) && map.getTerrain(tile.x(), tile.y()).isWalkable();
    }

    public GridPoint departure(TileMap map, GridPoint from, GridPoint to) {
        if (!map.isInside(from.x(), from.y()) || !map.isInside(to.x(), to.y())
                || map.areConnected(from.x(), from.y(), to.x(), to.y())) {
            return null;
        }
        if (connected(map, from, mainland) && connected(map, to, island)) {
            return mainland;
        }
        return connected(map, from, island) && connected(map, to, mainland) ? island : null;
    }

    private boolean connected(TileMap map, GridPoint from, GridPoint to) {
        return map.areConnected(from.x(), from.y(), to.x(), to.y());
    }

    public GridPoint other(GridPoint landing) {
        return mainland.equals(landing) ? island : mainland;
    }

    public static PositionComponent center(TileMap map, GridPoint tile) {
        return new PositionComponent((tile.x() + 0.5) * map.getTileSize(), (tile.y() + 0.5) * map.getTileSize());
    }
}
