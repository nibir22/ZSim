package com.zsim.desktop.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.zsim.core.components.BuildingComponent;
import com.zsim.core.components.PositionComponent;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TerrainType;

import java.util.EnumMap;

public final class CountyOverview {

    private static final int TEXTURE_WIDTH = 480;
    private static final Color PANEL = Color.valueOf("20262C");
    private static final Color LANDMARK = Color.valueOf("DDD7BC");
    private static final Color VIEW = Color.valueOf("FFDA88");
    private static final EnumMap<TerrainType, Color> TERRAIN = terrainColors();

    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final Matrix4 projection = new Matrix4();
    private final Rectangle mapFrame = new Rectangle();
    private Texture preview;
    private WorldState displayedWorld;
    private boolean open;

    public boolean isOpen() {
        return open;
    }

    public void toggle() {
        open = !open;
    }

    public void reset() {
        open = false;
        displayedWorld = null;
        if (preview != null) {
            preview.dispose();
            preview = null;
        }
    }

    public boolean navigate(WorldState world, OrthographicCamera camera, float x, float screenY) {
        layout(world);
        float y = Gdx.graphics.getHeight() - screenY;
        if (!mapFrame.contains(x, y)) {
            return false;
        }

        camera.position.set(
                (float) world.getTileMap().getWorldWidth() * (x - mapFrame.x) / mapFrame.width,
                (float) world.getTileMap().getWorldHeight() * (y - mapFrame.y) / mapFrame.height,
                0
        );
        camera.update();
        open = false;
        return true;
    }

    public void render(WorldState world, OrthographicCamera camera) {
        if (!open) {
            return;
        }

        if (displayedWorld != world) {
            redraw(world);
        }
        layout(world);
        projection.setToOrtho2D(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());

        shapes.setProjectionMatrix(projection);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(PANEL);
        shapes.rect(mapFrame.x - 12, mapFrame.y - 36, mapFrame.width + 24, mapFrame.height + 78);
        shapes.end();

        batch.setProjectionMatrix(projection);
        batch.begin();
        batch.draw(preview, mapFrame.x, mapFrame.y, mapFrame.width, mapFrame.height);
        font.setColor(Color.WHITE);
        font.draw(batch, world.getName(), mapFrame.x, mapFrame.y + mapFrame.height + 28);
        font.setColor(Color.LIGHT_GRAY);
        String instructions = world.getEvacuationExits().isEmpty()
                ? "Click to move camera  |  M to close" : "Blue markers: evacuation exits  |  Click to move camera  |  M to close";
        font.draw(batch, instructions, mapFrame.x, mapFrame.y - 10);
        batch.end();

        float scaleX = mapFrame.width / (float) world.getTileMap().getWorldWidth();
        float scaleY = mapFrame.height / (float) world.getTileMap().getWorldHeight();
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(Color.SKY);
        for (var exit : world.getEvacuationExits()) {
            var position = exit.position(world.getTileMap());
            shapes.circle(mapFrame.x + (float) position.x() * scaleX,
                    mapFrame.y + (float) position.y() * scaleY, 4, 12);
        }
        shapes.end();
        float halfWidth = camera.viewportWidth * camera.zoom / 2;
        float halfHeight = camera.viewportHeight * camera.zoom / 2;
        float left = Math.clamp((camera.position.x - halfWidth) * scaleX, 0, mapFrame.width);
        float right = Math.clamp((camera.position.x + halfWidth) * scaleX, 0, mapFrame.width);
        float bottom = Math.clamp((camera.position.y - halfHeight) * scaleY, 0, mapFrame.height);
        float top = Math.clamp((camera.position.y + halfHeight) * scaleY, 0, mapFrame.height);

        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(VIEW);
        shapes.rect(mapFrame.x + left, mapFrame.y + bottom, right - left, top - bottom);
        shapes.end();
    }

    private void layout(WorldState world) {
        float aspect = (float) (world.getTileMap().getWorldWidth() / world.getTileMap().getWorldHeight());
        float availableWidth = Math.max(1, Math.min(780, Gdx.graphics.getWidth() - 48));
        float availableHeight = Math.max(1, Math.min(510, Gdx.graphics.getHeight() - 110));
        float width = Math.min(availableWidth, availableHeight * aspect);
        float height = width / aspect;
        mapFrame.set((Gdx.graphics.getWidth() - width) / 2, (Gdx.graphics.getHeight() - height) / 2,
                width, height);
    }

    private void redraw(WorldState world) {
        if (preview != null) {
            preview.dispose();
        }
        var map = world.getTileMap();
        int height = Math.max(1, Math.round(TEXTURE_WIDTH * (float) map.getHeight() / map.getWidth()));
        Pixmap pixels = new Pixmap(TEXTURE_WIDTH, height, Pixmap.Format.RGBA8888);
        try {
            for (int y = 0; y < height; y++) {
                int tileY = (height - 1 - y) * map.getHeight() / height;
                for (int x = 0; x < TEXTURE_WIDTH; x++) {
                    int tileX = x * map.getWidth() / TEXTURE_WIDTH;
                    pixels.drawPixel(x, y, Color.rgba8888(TERRAIN.get(map.getTerrain(tileX, tileY))));
                }
            }

            pixels.setColor(LANDMARK);
            for (var building : world.getEntities()) {
                if (!building.hasComponent(BuildingComponent.class)) {
                    continue;
                }
                PositionComponent origin = building.getComponent(PositionComponent.class).orElseThrow();
                int x = (int) (origin.x() * TEXTURE_WIDTH / map.getWorldWidth());
                int y = height - 1 - (int) (origin.y() * height / map.getWorldHeight());
                pixels.fillRectangle(x, y, 2, 2);
            }

            preview = new Texture(pixels);
            displayedWorld = world;
        } finally {
            pixels.dispose();
        }
    }

    private static EnumMap<TerrainType, Color> terrainColors() {
        var colors = new EnumMap<TerrainType, Color>(TerrainType.class);
        colors.put(TerrainType.WATER, Color.valueOf("36566D"));
        colors.put(TerrainType.FOREST, Color.valueOf("28483C"));
        colors.put(TerrainType.GRASS, Color.valueOf("527054"));
        colors.put(TerrainType.FARMLAND, Color.valueOf("82734A"));
        colors.put(TerrainType.ROAD, Color.valueOf("B7B6AA"));
        colors.put(TerrainType.DIRT, Color.valueOf("8A745A"));
        colors.put(TerrainType.SAND, Color.valueOf("BDA47E"));
        return colors;
    }

    public void dispose() {
        reset();
        batch.dispose();
        font.dispose();
        shapes.dispose();
    }
}
