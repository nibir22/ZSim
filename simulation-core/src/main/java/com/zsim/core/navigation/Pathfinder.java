package com.zsim.core.navigation;

import com.zsim.core.world.terrain.TileMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

public final class Pathfinder {

    private static final int[][] DIRECTIONS = {
            {1, 0},
            {-1, 0},
            {0, 1},
            {0, -1}
    };

    private record Node(
            int index,
            double gScore,
            double fScore
    ) {
    }

    public List<GridPoint> findPath(
            TileMap map,
            GridPoint start,
            GridPoint goal
    ) {

        if (!isWalkable(map, start.x(), start.y())
                || !isWalkable(map, goal.x(), goal.y())) {
            return List.of();
        }

        int width = map.getWidth();
        int size = Math.multiplyExact(
                width, map.getHeight()
        );

        int startIndex = index(start.x(), start.y(), width);
        int goalIndex = index(goal.x(), goal.y(), width);

        double[] scores = new double[size];
        int[] parents = new int[size];

        Arrays.fill(scores, Double.POSITIVE_INFINITY);
        Arrays.fill(parents, -1);

        PriorityQueue<Node> open = new PriorityQueue<>(
                Comparator.comparingDouble(Node::fScore)
                        .thenComparingInt(Node::index)
        );

        scores[startIndex] = 0;

        open.add(new Node(
                startIndex,
                0,
                heuristic(start.x(), start.y(), goal)
        ));

        while (!open.isEmpty()) {

            Node current = open.poll();

            if (current.gScore() > scores[current.index()]) {
                continue;
            }

            if (current.index() == goalIndex) {
                return reconstruct(
                        parents, goalIndex, width
                );
            }

            int x = current.index() % width;
            int y = current.index() / width;

            for (int[] direction : DIRECTIONS) {

                int nx = x + direction[0];
                int ny = y + direction[1];

                if (!isWalkable(map, nx, ny)) {
                    continue;
                }

                int nextIndex = index(nx, ny, width);

                double currentMultiplier = map
                        .getTerrain(x, y)
                        .getMovementMultiplier();

                double nextMultiplier = map
                        .getTerrain(nx, ny)
                        .getMovementMultiplier();

                double cost = 0.5 * (
                        1.0 / currentMultiplier
                        + 1.0 / nextMultiplier
                );

                double tentativeScore =
                        current.gScore() + cost;

                if (tentativeScore >= scores[nextIndex]) {
                    continue;
                }

                parents[nextIndex] = current.index();
                scores[nextIndex] = tentativeScore;

                open.add(new Node(
                        nextIndex,
                        tentativeScore,
                        tentativeScore + heuristic(nx, ny, goal)
                ));
            }
        }

        return List.of();
    }

    private List<GridPoint> reconstruct(
            int[] parents,
            int goalIndex,
            int width
    ) {

        List<GridPoint> path = new ArrayList<>();

        int current = goalIndex;

        while (current != -1) {

            path.add(new GridPoint(
                    current % width,
                    current / width
            ));

            current = parents[current];
        }

        Collections.reverse(path);

        return List.copyOf(path);
    }

    private double heuristic(
            int x,
            int y,
            GridPoint goal
    ) {
        return Math.abs(x - goal.x())
                + Math.abs(y - goal.y());
    }

    private int index(int x, int y, int width) {
        return y * width + x;
    }

    private boolean isWalkable(
            TileMap map,
            int x,
            int y
    ) {
        return map.isInside(x, y)
                && map.getTerrain(x, y).isWalkable();
    }
}
