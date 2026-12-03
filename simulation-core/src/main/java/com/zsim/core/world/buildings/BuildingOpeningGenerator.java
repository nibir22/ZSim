package com.zsim.core.world.buildings;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;

import java.util.Locale;

public final class BuildingOpeningGenerator {

    private enum Side {

        SOUTH(0, -1),
        NORTH(0, 1),
        WEST(-1, 0),
        EAST(1, 0);

        private final double normalX;
        private final double normalY;

        Side(double normalX, double normalY) {

            this.normalX = normalX;
            this.normalY = normalY;
        }

        public Side opposite() {

            return switch (this) {

                case SOUTH -> NORTH;
                case NORTH -> SOUTH;
                case WEST -> EAST;
                case EAST -> WEST;
            };
        }
    }

    public void generate(WorldState world) {

        int buildings = 0;
        int openings = 0;

        for (Entity entity : world.getEntities()) {

            BuildingComponent structure = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            PositionComponent origin = entity
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (structure == null
                    || origin == null
                    || entity.hasComponent(
                            BuildingOpeningsComponent.class
                    )) {

                continue;
            }

            BuildingOpeningsComponent result =
                    create(
                            world.getTileMap(),
                            structure,
                            origin
                    );

            entity.addComponent(result);

            buildings++;
            openings += result.getOpenings().size();
        }

        if (buildings > 0) {

            System.out.println(
                    "Generated " + openings
                    + " building openings across "
                    + buildings + " buildings."
            );
        }
    }

    private BuildingOpeningsComponent create(
            TileMap map,
            BuildingComponent structure,
            PositionComponent origin
    ) {

        BuildingOpeningsComponent result =
                new BuildingOpeningsComponent();

        String template = structure.templateId()
                .toLowerCase(Locale.ROOT);

        boolean industrial =
                template.contains("warehouse")
                || template.contains("workshop")
                || template.contains("hardware");

        boolean large =
                structure.width()
                        * structure.height() >= 1000;

        boolean trailer =
                template.contains("trailer");

        Side front = findRoadFacingSide(
                map, structure, origin
        );

        // Primary public or residential entrance.
        add(
                result, structure, origin,
                front, 0.5, OpeningType.DOOR
        );

        if (!trailer) {

            // Secondary entrance or emergency exit.
            add(
                    result, structure, origin,
                    front.opposite(),
                    0.5,
                    OpeningType.DOOR
            );
        }

        if (industrial) {

            add(
                    result, structure, origin,
                    front, 0.8,
                    OpeningType.GARAGE_DOOR
            );

            add(
                    result, structure, origin,
                    front.opposite(), 0.2,
                    OpeningType.WINDOW
            );

        } else {

            for (Side side : Side.values()) {

                add(
                        result, structure, origin,
                        side, 0.25,
                        OpeningType.WINDOW
                );

                if (!trailer) {

                    add(
                            result, structure, origin,
                            side, 0.75,
                            OpeningType.WINDOW
                    );
                }
            }
        }

        if (large && !industrial) {

            add(
                    result, structure, origin,
                    front, 0.125,
                    OpeningType.DOOR
            );

            add(
                    result, structure, origin,
                    front.opposite(), 0.875,
                    OpeningType.DOOR
            );
        }

        return result;
    }

    private Side findRoadFacingSide(
            TileMap map,
            BuildingComponent building,
            PositionComponent origin
    ) {

        Side best = Side.SOUTH;

        double bestDistance =
                Double.POSITIVE_INFINITY;

        for (Side side : Side.values()) {

            double[] midpoint = boundary(
                    building, origin, side, 0.5
            );

            double step = map.getTileSize() / 2.0;

            for (double distance = step;
                 distance <= 150;
                 distance += step) {

                double x = midpoint[0]
                        + side.normalX * distance;

                double y = midpoint[1]
                        + side.normalY * distance;

                int tx = (int) Math.floor(
                        x / map.getTileSize()
                );

                int ty = (int) Math.floor(
                        y / map.getTileSize()
                );

                if (!map.isInside(tx, ty)) {
                    break;
                }

                if (map.getTerrain(tx, ty)
                        == TerrainType.ROAD) {

                    if (distance < bestDistance) {

                        bestDistance = distance;
                        best = side;
                    }

                    break;
                }
            }
        }

        return best;
    }

    private void add(
            BuildingOpeningsComponent result,
            BuildingComponent building,
            PositionComponent origin,
            Side side,
            double fraction,
            OpeningType type
    ) {

        double[] point = boundary(
                building, origin, side, fraction
        );

        result.add(
                new BuildingOpening(
                        result.getOpenings().size() + 1,
                        type,
                        point[0],
                        point[1],
                        side.normalX,
                        side.normalY
                )
        );
    }

    private double[] boundary(
            BuildingComponent building,
            PositionComponent origin,
            Side side,
            double fraction
    ) {

        return switch (side) {

            case SOUTH -> new double[] {

                    origin.x()
                            + building.width() * fraction,
                    origin.y()
            };

            case NORTH -> new double[] {

                    origin.x()
                            + building.width() * fraction,
                    origin.y() + building.height()
            };

            case WEST -> new double[] {

                    origin.x(),
                    origin.y()
                            + building.height() * fraction
            };

            case EAST -> new double[] {

                    origin.x() + building.width(),
                    origin.y()
                            + building.height() * fraction
            };
        };
    }
}
