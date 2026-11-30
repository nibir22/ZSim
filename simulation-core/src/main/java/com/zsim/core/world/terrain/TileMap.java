package com.zsim.core.world.terrain;

import java.util.Arrays;
import java.util.Objects;

public final class TileMap {

    private final int width;
    private final int height;
    private final double tileSize;

    private final TerrainType[] tiles;

    public TileMap(
            int width,
            int height,
            double tileSize
    ) {
        if (width <= 0 || height <= 0
                || !Double.isFinite(tileSize)
                || tileSize <= 0) {
            throw new IllegalArgumentException(
                    "Invalid map dimensions or tile size."
            );
        }

        this.width = width;
        this.height = height;
        this.tileSize = tileSize;

        this.tiles = new TerrainType[
                Math.multiplyExact(width, height)
                ];

        Arrays.fill(tiles, TerrainType.GRASS);
    }

    public TerrainType getTerrain(int x, int y) {
        return tiles[getIndex(x, y)];
    }

    public void setTerrain(
            int x,
            int y,
            TerrainType terrain
    ) {
        tiles[getIndex(x, y)] =
                Objects.requireNonNull(terrain);
    }

    public boolean isInside(int x, int y) {
        return x >= 0 && x < width
                && y >= 0 && y < height;
    }

    private int getIndex(int x, int y) {
        if (!isInside(x, y)) {
            throw new IndexOutOfBoundsException(
                    "Tile is outside the map."
            );
        }

        return y * width + x;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public double getTileSize() {
        return tileSize;
    }

    public double getWorldWidth() {
        return width * tileSize;
    }

    public double getWorldHeight() {
        return height * tileSize;
    }
}
