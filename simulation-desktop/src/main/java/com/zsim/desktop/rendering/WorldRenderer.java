package com.zsim.desktop.rendering;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.zsim.core.components.BuildingComponent;
import com.zsim.core.components.PositionComponent;
import com.zsim.core.components.RoadVehicle;
import com.zsim.core.components.LakeFerry;
import com.zsim.core.components.StructuralIntegrityComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.components.BuildingConditionComponent;
import com.zsim.core.components.FortificationComponent;

public final class WorldRenderer {

    private final ShapeRenderer renderer = new ShapeRenderer();

    private static final Color GRASS = Color.valueOf("728C52");
    private static final Color FOREST = Color.valueOf("3C5938");
    private static final Color ROAD = Color.valueOf("898E8E");
    private static final Color WATER = Color.valueOf("497E99");
    private static final Color FARMLAND = Color.valueOf("AAA25F");
    private static final Color DIRT = Color.valueOf("997B57");
    private static final Color PARKED_VEHICLE = Color.valueOf("B8C6CC");
    private static final Color BROKEN_VEHICLE = Color.valueOf("965C50");
    private static final Color MOVING_VEHICLE = Color.valueOf("ECB979");
    private static final Color SAND = Color.valueOf("D6C6A0");

    public void render(
            WorldState world,
            OrthographicCamera camera,
            Entity selectedBuilding
    ) {
        renderer.setProjectionMatrix(camera.combined);

        renderer.begin(ShapeRenderer.ShapeType.Filled);

        renderTerrain(world.getTileMap(), camera);
        renderBuildings(world);

        renderer.end();

        if (selectedBuilding != null) {
            renderSelection(selectedBuilding);
        }
    }

    private void renderTerrain(
            TileMap map,
            OrthographicCamera camera
    ) {
        float size = (float) map.getTileSize();

        float halfWidth =
                camera.viewportWidth * camera.zoom / 2f;

        float halfHeight =
                camera.viewportHeight * camera.zoom / 2f;

        int startX = Math.max(0,
                (int) Math.floor(
                        (camera.position.x - halfWidth) / size
                ));

        int startY = Math.max(0,
                (int) Math.floor(
                        (camera.position.y - halfHeight) / size
                ));

        int endX = Math.min(map.getWidth(),
                (int) Math.ceil(
                        (camera.position.x + halfWidth) / size
                ));

        int endY = Math.min(map.getHeight(),
                (int) Math.ceil(
                        (camera.position.y + halfHeight) / size
                ));

        for (int y = startY; y < endY; y++) {
            for (int x = startX; x < endX; x++) {

                renderer.setColor(
                        getTerrainColor(map.getTerrain(x, y))
                );

                renderer.rect(
                        x * size,
                        y * size,
                        size,
                        size
                );
            }
        }
    }

    private void renderBuildings(WorldState world) {

        renderer.setColor(Color.SKY);
        for (var exit : world.getEvacuationExits()) {
            var position = exit.position(world.getTileMap());
            renderer.circle((float) position.x(), (float) position.y(), 5, 12);
        }

        for (Entity entity : world.getEntities()) {

            if (entity.hasComponent(LakeFerry.class)) {
                PositionComponent position = entity.getComponent(PositionComponent.class).orElseThrow();
                renderer.setColor(PARKED_VEHICLE);
                renderer.ellipse((float) position.x() - 5, (float) position.y() - 2, 10, 4, 10);
                continue;
            }

            RoadVehicle vehicle = entity.getComponent(RoadVehicle.class).orElse(null);
            if (vehicle != null) {
                PositionComponent position = entity.getComponent(PositionComponent.class).orElseThrow();
                Color color = vehicle.needsRepair() ? BROKEN_VEHICLE
                        : vehicle.getDriverId() == null ? PARKED_VEHICLE : MOVING_VEHICLE;
                renderer.setColor(color);
                renderer.rect((float) position.x() - 3.5f, (float) position.y() - 2, 7, 4);
                continue;
            }

            BuildingComponent building = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            PositionComponent position = entity
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (building == null || position == null) {
                continue;
            }

            StructuralIntegrityComponent structure = entity
                    .getComponent(StructuralIntegrityComponent.class)
                    .orElseThrow();

            BuildingConditionComponent condition = entity
                    .getComponent(BuildingConditionComponent.class)
                    .orElse(null);

            FortificationComponent fortification = entity
                    .getComponent(FortificationComponent.class)
                    .orElse(null);

            float x = (float) position.x();
            float y = (float) position.y();
            float width = (float) building.width();
            float height = (float) building.height();

            if (fortification != null
                    && fortification.isFenced()) {

                renderer.setColor(Color.LIGHT_GRAY);

                renderer.rect(
                        x - 4, y - 4,
                        width + 8, height + 8
                );

                renderer.setColor(GRASS);

                renderer.rect(
                        x - 3, y - 3,
                        width + 6, height + 6
                );
            }

            renderer.setColor(Color.DARK_GRAY);

            renderer.rect(
                    x - 0.5f,
                    y - 0.5f,
                    width + 1,
                    height + 1
            );

            Color color = getBuildingColor(
                    building.templateId()
            );

            float brightness = 0.35f
                    + 0.65f * (float) structure.getIntegrity() / 100f;

            renderer.setColor(
                    color.r * brightness,
                    color.g * brightness,
                    color.b * brightness,
                    1f
            );

            if (structure.isDestroyed()) {
                renderer.setColor(Color.valueOf("302D2A"));
            } else if (condition != null
                    && condition.isFireDamaged()) {
                renderer.setColor(Color.valueOf("514640"));
            }

            renderer.rect(x, y, width, height);

            if (fortification != null
                    && fortification.isBarricaded()) {

                renderer.setColor(Color.valueOf("AD7848"));

                renderer.rect(x, y, width, 1f);
                renderer.rect(x, y + height - 1f, width, 1f);
                renderer.rect(x, y, 1f, height);
                renderer.rect(x + width - 1f, y, 1f, height);
            }
        }
    }

    private void renderSelection(Entity entity) {

        PositionComponent position = entity
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent building = entity
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        renderer.begin(ShapeRenderer.ShapeType.Line);
        renderer.setColor(Color.YELLOW);

        renderer.rect(
                (float) position.x() - 2,
                (float) position.y() - 2,
                (float) building.width() + 4,
                (float) building.height() + 4
        );

        renderer.end();
    }

    private Color getTerrainColor(TerrainType terrain) {
        return switch (terrain) {
            case GRASS -> GRASS;
            case FOREST -> FOREST;
            case ROAD -> ROAD;
            case WATER -> WATER;
            case FARMLAND -> FARMLAND;
            case DIRT -> DIRT;
            case SAND -> SAND;
        };
    }

    private Color getBuildingColor(String templateId) {
        return switch (templateId) {
            case "hospital_medium" -> Color.WHITE;
            case "pharmacy_small" -> Color.TEAL;
            case "police_station" -> Color.ROYAL;
            case "warehouse_large", "warehouse_distribution" -> Color.LIGHT_GRAY;
            case "farm_small" -> Color.BROWN;
            default -> Color.TAN;
        };
    }

    public void dispose() {
        renderer.dispose();
    }
}
