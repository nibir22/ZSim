package com.zsim.core.world.terrain;

import java.util.Arrays;
import java.util.Objects;

public final class TileMap {

    private final int width;
    private final int height;
    private final double tileSize;

    private final TerrainType[] tiles;
    private volatile int[] walkableRegions;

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
        Objects.requireNonNull(terrain);
        int index = getIndex(x, y);
        if (tiles[index].isWalkable() != terrain.isWalkable()) {
            walkableRegions = null;
        }
        tiles[index] = terrain;
    }

    public boolean areConnected(int fromX, int fromY, int toX, int toY) {
        int start = getIndex(fromX, fromY);
        int end = getIndex(toX, toY);
        if (!tiles[start].isWalkable() || !tiles[end].isWalkable()) {
            return false;
        }
        int[] regions = walkableRegions;
        if (regions == null) {
            regions = labelWalkableRegions();
            walkableRegions = regions;
        }
        return regions[start] == regions[end];
    }

    private int[] labelWalkableRegions() {
        int[] labels = new int[tiles.length];
        int[] queue = new int[tiles.length];
        int region = 0;
        for (int start = 0; start < tiles.length; start++) {
            if (labels[start] != 0 || !tiles[start].isWalkable()) {
                continue;
            }

            labels[start] = ++region;
            queue[0] = start;
            int end = 1;
            for (int head = 0; head < end; head++) {
                int current = queue[head];
                int x = current % width;
                if (x > 0) {
                    end = enqueue(current - 1, region, labels, queue, end);
                }
                if (x < width - 1) {
                    end = enqueue(current + 1, region, labels, queue, end);
                }
                if (current >= width) {
                    end = enqueue(current - width, region, labels, queue, end);
                }
                if (current < tiles.length - width) {
                    end = enqueue(current + width, region, labels, queue, end);
                }
            }
        }
        return labels;
    }

    private int enqueue(int index, int region, int[] labels, int[] queue, int end) {
        if (labels[index] != 0 || !tiles[index].isWalkable()) {
            return end;
        }
        labels[index] = region;
        queue[end] = index;
        return end + 1;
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
