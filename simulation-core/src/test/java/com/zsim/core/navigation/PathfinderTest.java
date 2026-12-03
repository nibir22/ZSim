package com.zsim.core.navigation;

import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PathfinderTest {

    private final Pathfinder pathfinder = new Pathfinder();

    @Test
    void connectivityUpdatesWhenABridgeOpensAndCloses() {
        TileMap map = new TileMap(5, 5, 10);
        for (int y = 0; y < 5; y++) {
            map.setTerrain(2, y, TerrainType.WATER);
        }
        GridPoint west = new GridPoint(0, 2);
        GridPoint east = new GridPoint(4, 2);
        Pathfinder router = new Pathfinder();

        assertTrue(router.findPath(map, west, east).isEmpty());

        map.setTerrain(2, 2, TerrainType.ROAD);
        var path = router.findPath(map, west, east);
        assertFalse(path.isEmpty());
        assertTrue(path.contains(new GridPoint(2, 2)));

        map.setTerrain(2, 2, TerrainType.WATER);
        assertTrue(router.findPath(map, west, east).isEmpty());
    }

    @Test
    void findsPathAcrossOpenTerrain() {

        TileMap map = new TileMap(10, 10, 10);

        GridPoint start = new GridPoint(0, 0);
        GridPoint goal = new GridPoint(9, 9);

        var path = pathfinder.findPath(map, start, goal);

        assertFalse(path.isEmpty());
        assertEquals(start, path.getFirst());
        assertEquals(goal, path.getLast());
        assertEquals(19, path.size());
    }

    @Test
    void navigatesAroundWater() {

        TileMap map = new TileMap(10, 10, 10);

        for (int y = 0; y < 9; y++) {
            map.setTerrain(5, y, TerrainType.WATER);
        }

        var path = pathfinder.findPath(
                map,
                new GridPoint(2, 2),
                new GridPoint(8, 2)
        );

        assertFalse(path.isEmpty());

        for (GridPoint point : path) {

            assertTrue(
                    map.getTerrain(
                            point.x(), point.y()
                    ).isWalkable()
            );
        }

        assertTrue(path.contains(new GridPoint(5, 9)));
    }

    @Test
    void rejectsUnreachableDestination() {

        TileMap map = new TileMap(10, 10, 10);

        for (int y = 0; y < 10; y++) {
            map.setTerrain(5, y, TerrainType.WATER);
        }

        var path = pathfinder.findPath(
                map,
                new GridPoint(2, 2),
                new GridPoint(8, 2)
        );

        assertTrue(path.isEmpty());
    }

    @Test
    void rejectsDestinationInWater() {

        TileMap map = new TileMap(10, 10, 10);

        map.setTerrain(5, 5, TerrainType.WATER);

        var path = pathfinder.findPath(
                map,
                new GridPoint(0, 0),
                new GridPoint(5, 5)
        );

        assertTrue(path.isEmpty());
    }

    @Test
    void prefersFasterTerrain() {

        TileMap map = new TileMap(10, 3, 10);

        for (int x = 1; x < 9; x++) {
            map.setTerrain(x, 1, TerrainType.FOREST);
        }

        var path = pathfinder.findPath(
                map,
                new GridPoint(0, 1),
                new GridPoint(9, 1)
        );

        assertFalse(path.isEmpty());

        assertTrue(path.stream().noneMatch(
                point -> map.getTerrain(
                        point.x(), point.y()
                ) == TerrainType.FOREST
        ));
    }

    @Test
    void sameInputProducesSamePath() {

        TileMap map = new TileMap(10, 10, 10);

        GridPoint start = new GridPoint(0, 0);
        GridPoint goal = new GridPoint(9, 9);

        assertEquals(
                pathfinder.findPath(map, start, goal),
                pathfinder.findPath(map, start, goal)
        );
    }

    @Test
    void handlesIdenticalStartAndGoal() {

        TileMap map = new TileMap(10, 10, 10);

        GridPoint point = new GridPoint(3, 3);

        var path = pathfinder.findPath(
                map, point, point
        );

        assertEquals(1, path.size());
        assertEquals(point, path.getFirst());
    }
}
