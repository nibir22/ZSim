package com.zsim.desktop.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;

public final class HudRenderer {

    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final Matrix4 projection = new Matrix4();

    public void render(WorldState world, Entity selected) {

        projection.setToOrtho2D(
                0, 0,
                Gdx.graphics.getWidth(),
                Gdx.graphics.getHeight()
        );

        batch.setProjectionMatrix(projection);
        batch.begin();

        float y = Gdx.graphics.getHeight() - 20;

        font.setColor(Color.WHITE);

        font.draw(batch, "ZSim | " + world.getName(), 20, y);
        y -= 22;

        font.draw(batch, "Seed: " + world.getSeed(), 20, y);
        y -= 22;

        font.draw(batch,
                "Buildings: " + world.getEntities().stream()
                        .filter(e -> e.hasComponent(BuildingComponent.class))
                        .count(), 20, y);
        y -= 22;

        font.draw(batch,
                "FPS: " + Gdx.graphics.getFramesPerSecond(),
                20, y);
        y -= 35;

        font.draw(batch, "WASD / Arrows: Move", 20, y);
        y -= 22;

        font.draw(batch, "Mouse wheel: Zoom", 20, y);
        y -= 22;

        font.draw(batch, "Left click: Select building", 20, y);
        y -= 22;

        font.draw(batch, "R: Generate new seed", 20, y);
        y -= 35;

        if (selected != null) {
            renderBuilding(selected, y);
        }

        batch.end();
    }

    private void renderBuilding(Entity entity, float y) {

        BuildingComponent building = entity
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        font.setColor(Color.YELLOW);

        font.draw(batch, "SELECTED BUILDING", 20, y);
        y -= 25;

        font.setColor(Color.WHITE);

        font.draw(batch, building.name(), 20, y);
        y -= 22;

        font.draw(batch, "ID: " + entity.getId(), 20, y);
        y -= 22;

        font.draw(batch, "Template: " + building.templateId(), 20, y);
        y -= 22;

        StructuralIntegrityComponent structure = entity
                .getComponent(StructuralIntegrityComponent.class)
                .orElse(null);

        if (structure != null) {
            font.draw(batch,
                    "Integrity: " + structure.getIntegrity() + "%",
                    20, y);

            y -= 22;
        }
        BuildingConditionComponent condition = entity
                .getComponent(BuildingConditionComponent.class)
                .orElse(null);

        FortificationComponent fortification = entity
                .getComponent(FortificationComponent.class)
                .orElse(null);

        if (condition != null) {

            font.draw(batch,
                    "Fire damage: " + condition.isFireDamaged(),
                    20, y);
            y -= 22;

            font.draw(batch,
                    "Previously looted: " + condition.isPreviouslyLooted(),
                    20, y);
            y -= 22;
        }

        if (fortification != null) {

            font.draw(batch,
                    "Barricaded: " + fortification.isBarricaded(),
                    20, y);
            y -= 22;

            font.draw(batch,
                    "Fenced: " + fortification.isFenced(),
                    20, y);
            y -= 22;
        }

        InventoryComponent inventory = entity
                .getComponent(InventoryComponent.class)
                .orElse(null);

        if (inventory != null) {

            y -= 10;

            font.setColor(Color.LIME);
            font.draw(batch, "Inventory", 20, y);
            font.setColor(Color.WHITE);

            y -= 22;

            for (var entry : inventory.getResources().entrySet()) {

                font.draw(batch,
                        entry.getKey().name()
                                + ": " + entry.getValue(),
                        20, y);

                y -= 20;
            }

            if (inventory.isEmpty()) {
                font.draw(batch, "Empty", 20, y);
            }
        }
    }


    public void renderSimulationStatus(
            com.zsim.core.simulation.SimulationEngine engine
    ) {

        projection.setToOrtho2D(
                0, 0,
                Gdx.graphics.getWidth(),
                Gdx.graphics.getHeight()
        );

        batch.setProjectionMatrix(projection);
        batch.begin();

        float x = 20;
        float y = 90;

        font.setColor(Color.WHITE);

        font.draw(
                batch,
                engine.getClock().getFormattedTime(),
                x, y
        );

        font.setColor(
                engine.isPaused()
                        ? Color.YELLOW
                        : Color.LIME
        );

        font.draw(
                batch,
                engine.isPaused()
                        ? "PAUSED"
                        : "RUNNING - " + engine.getSpeed() + "x",
                x, y - 22
        );

        font.setColor(Color.WHITE);

        font.draw(
                batch,
                "SPACE: Pause | 1-5: Speed | ESC: Menu",
                x, y - 44
        );

        font.draw(
                batch,
                "Humans: " + engine.getHumanCount()
                        + " | Ticks: " + engine.getTickCount(),
                x, y - 66
        );

        batch.end();
    }

    public void dispose() {
        batch.dispose();
        font.dispose();
    }
}
