package com.zsim.core.navigation;

import com.zsim.core.world.terrain.TileMap;

public final class DirectNavigation {

    private DirectNavigation() {
    }

    public static boolean canTravel(
            TileMap map,
            double ax,
            double ay,
            double bx,
            double by
    ) {

        if (!Double.isFinite(ax)
                || !Double.isFinite(ay)
                || !Double.isFinite(bx)
                || !Double.isFinite(by)) {

            return false;
        }

        double size = map.getTileSize();

        int x = (int) Math.floor(ax / size);
        int y = (int) Math.floor(ay / size);

        int endX = (int) Math.floor(bx / size);
        int endY = (int) Math.floor(by / size);

        double dx = bx - ax;
        double dy = by - ay;

        int stepX = Double.compare(dx, 0);
        int stepY = Double.compare(dy, 0);

        double deltaX = stepX == 0
                ? Double.POSITIVE_INFINITY
                : size / Math.abs(dx);

        double deltaY = stepY == 0
                ? Double.POSITIVE_INFINITY
                : size / Math.abs(dy);

        double nextX = stepX == 0
                ? Double.POSITIVE_INFINITY
                : ((stepX > 0 ? x + 1 : x)
                    * size - ax) / dx;

        double nextY = stepY == 0
                ? Double.POSITIVE_INFINITY
                : ((stepY > 0 ? y + 1 : y)
                    * size - ay) / dy;

        while (true) {

            if (!walkable(map, x, y)) {
                return false;
            }

            if (x == endX && y == endY) {
                return true;
            }

            if (nextX < nextY) {

                x += stepX;
                nextX += deltaX;

            } else if (nextY < nextX) {

                y += stepY;
                nextY += deltaY;

            } else {

                // Do not cut diagonally through
                // blocked terrain corners.
                if (!walkable(map, x + stepX, y)
                        || !walkable(map, x, y + stepY)) {

                    return false;
                }

                x += stepX;
                y += stepY;

                nextX += deltaX;
                nextY += deltaY;
            }
        }
    }

    private static boolean walkable(
            TileMap map,
            int x,
            int y
    ) {

        return map.isInside(x, y)
                && map.getTerrain(x, y).isWalkable();
    }
}
