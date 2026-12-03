package com.zsim.core.navigation;

import com.zsim.core.world.terrain.TileMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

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

    private static final Comparator<Node> OPEN_ORDER = (left, right) -> {
        int byEstimate = Double.compare(left.fScore(), right.fScore());
        if (byEstimate != 0) {
            return byEstimate;
        }
        int byProgress = Double.compare(right.gScore(), left.gScore());
        return byProgress != 0 ? byProgress : Integer.compare(left.index(), right.index());
    };

    private static final class SearchBuffers {
        private final double[] scores;
        private final int[] parents;
        private final int[] visited;
        private int generation;

        SearchBuffers(int size) {
            scores = new double[size];
            parents = new int[size];
            visited = new int[size];
        }

        void beginSearch() {
            if (generation == Integer.MAX_VALUE) {
                Arrays.fill(visited, 0);
                generation = 0;
            }
            generation++;
        }

        double score(int index) {
            return visited[index] == generation ? scores[index] : Double.POSITIVE_INFINITY;
        }

        void visit(int index, int parent, double score) {
            visited[index] = generation;
            scores[index] = score;
            parents[index] = parent;
        }
    }

    private final AtomicReference<SearchBuffers> availableBuffers =
            new AtomicReference<>();

    // Preserve the original API and existing tests.
    public List<GridPoint> findPath(
            TileMap map,
            GridPoint start,
            GridPoint goal
    ) {

        return findPath(
                map, start, goal,
                NavigationProfile.STANDARD
        );
    }

    public List<GridPoint> findPath(
            TileMap map,
            GridPoint start,
            GridPoint goal,
            NavigationProfile profile
    ) {

        return findPath(
                map, start, goal,
                profile,
                point -> true
        );
    }

    public List<GridPoint> findPath(
            TileMap map,
            GridPoint start,
            GridPoint goal,
            NavigationProfile profile,
            Predicate<GridPoint> accessible
    ) {

        if (!walkable(map, start)
                || !walkable(map, goal)
                || !map.areConnected(start.x(), start.y(), goal.x(), goal.y())
                || !accessible.test(goal)) {

            return List.of();
        }

        int width = map.getWidth();

        int size = Math.multiplyExact(
                width, map.getHeight()
        );

        SearchBuffers buffers = availableBuffers.getAndSet(null);
        if (buffers == null || buffers.scores.length != size) {
            buffers = new SearchBuffers(size);
        }

        try {
            return search(map, start, goal, profile, accessible, buffers);
        } finally {
            availableBuffers.compareAndSet(null, buffers);
        }
    }

    private List<GridPoint> search(
            TileMap map,
            GridPoint start,
            GridPoint goal,
            NavigationProfile profile,
            Predicate<GridPoint> accessible,
            SearchBuffers buffers
    ) {

        int width = map.getWidth();
        int startIndex = index(start, width);
        int goalIndex = index(goal, width);

        buffers.beginSearch();
        buffers.visit(startIndex, -1, 0);
        PriorityQueue<Node> open = new PriorityQueue<>(OPEN_ORDER);

        open.add(new Node(
                startIndex,
                0,
                heuristic(start, goal)
        ));

        while (!open.isEmpty()) {

            Node current = open.poll();

            if (current.gScore()
                    > buffers.score(current.index())) {

                continue;
            }

            if (current.index() == goalIndex) {

                return reconstruct(
                        buffers.parents, goalIndex, width
                );
            }

            int x = current.index() % width;
            int y = current.index() / width;

            double currentCost = profile.cost(
                    map.getTerrain(x, y)
            );

            for (int[] direction : DIRECTIONS) {

                GridPoint next = new GridPoint(
                        x + direction[0],
                        y + direction[1]
                );

                if (!walkable(map, next)
                        || !accessible.test(next)) {

                    continue;
                }

                int nextIndex = index(next, width);

                double nextCost = profile.cost(
                        map.getTerrain(
                                next.x(), next.y()
                        )
                );

                double edgeCost =
                        (currentCost + nextCost) * 0.5;

                double tentative =
                        current.gScore() + edgeCost;

                if (tentative >= buffers.score(nextIndex)) {
                    continue;
                }

                buffers.visit(nextIndex, current.index(), tentative);

                open.add(new Node(
                        nextIndex,
                        tentative,
                        tentative + heuristic(next, goal)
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

    private boolean walkable(
            TileMap map,
            GridPoint point
    ) {

        return map.isInside(point.x(), point.y())
                && map.getTerrain(
                        point.x(), point.y()
                ).isWalkable();
    }

    private double heuristic(
            GridPoint point,
            GridPoint goal
    ) {

        return Math.abs(point.x() - goal.x())
                + Math.abs(point.y() - goal.y());
    }

    private int index(GridPoint point, int width) {

        return point.y() * width + point.x();
    }
}
