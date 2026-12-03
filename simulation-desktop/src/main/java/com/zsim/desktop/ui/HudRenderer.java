package com.zsim.desktop.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.survival.Farming;
import com.zsim.core.simulation.systems.InfrastructureSystem;
import com.zsim.core.simulation.systems.InfrastructureSystem.Service;
import com.zsim.core.world.WorldState;

import java.util.Locale;

public final class HudRenderer {

    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final Matrix4 projection = new Matrix4();

    public void render(WorldState world, Entity selected, InfrastructureSystem infrastructure, long time) {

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
        y -= 22;
        font.draw(batch, "P: Feature agent  |  O: Roster  |  M: Map  |  C: Chronicle", 20, y);
        y -= 35;

        if (selected != null) {
            renderBuilding(selected, y, infrastructure, time);
        }

        batch.end();
    }

    private void renderBuilding(Entity entity, float y, InfrastructureSystem infrastructure, long time) {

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

        String power = infrastructure.isBuildingPowered(entity)
                ? (infrastructure.isOperating(Service.ELECTRICITY) ? "Grid" : "Backup generator")
                : entity.getComponent(BuildingPowerComponent.class).map(generator ->
                        generator.needsService() ? "Generator needs service" : "Off").orElse("Off");
        font.draw(batch, "Power: " + power, 20, y);
        y -= 22;
        RainCatchmentComponent rain = entity.getComponent(RainCatchmentComponent.class).orElse(null);
        if (rain != null) {
            font.draw(batch, "Rain tank: " + rain.getUntreatedWater() + " untreated", 20, y);
            y -= 22;
        }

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
                    "Barricade level: "
                            + fortification.getLevel().ordinal()
                            + " (" + fortification.getLevel() + ")",
                    20, y);
            y -= 22;

            font.draw(batch,
                    "Defense HP: "
                            + Math.round(fortification.getDurability())
                            + " / "
                            + Math.round(fortification.getMaximumDurability()),
                    20, y);
            y -= 22;


            font.draw(batch,
                    "Barricaded: " + fortification.isBarricaded(),
                    20, y);
            y -= 22;

            font.draw(batch,
                    "Fenced: " + fortification.isFenced(),
                    20, y);
            y -= 22;
        }

        BuildingOccupancyComponent occupancy = entity
                .getComponent(BuildingOccupancyComponent.class)
                .orElse(null);

        if (occupancy != null) {

            y -= 10;

            font.setColor(Color.SKY);
            font.draw(batch, "OCCUPANCY", 20, y);
            font.setColor(Color.WHITE);

            y -= 22;

            font.draw(batch,
                    "Residents: "
                            + occupancy.getResidentCount()
                            + " / "
                            + occupancy.getResidentialCapacity(),
                    20, y);

            y -= 22;

            font.draw(batch,
                    "Temporary occupants: "
                            + occupancy.getTemporaryOccupantCount(),
                    20, y);

            y -= 22;

            font.draw(batch,
                    "Available housing: "
                            + occupancy.getAvailableResidentialSpaces(),
                    20, y);

            y -= 22;

            font.draw(batch,
                    "Available shelter: "
                            + occupancy.getAvailableShelterSpaces(),
                    20, y);

            y -= 22;
        }

        InventoryComponent inventory = entity
                .getComponent(InventoryComponent.class)
                .orElse(null);

        int occupants = occupancy == null ? 1 : occupancy.getTotalOccupancy();
        int food = inventory == null ? 0 : inventory.getAmount(ResourceType.FOOD);
        Farming.Forecast forecast = Farming.forecast(entity, time, occupants, food);
        if (forecast != null) {
            font.draw(batch, String.format(Locale.ROOT, "Harvest in %.1f days | Expected food: %d",
                    forecast.daysUntilHarvest(), forecast.projectedFood()), 20, y);
            y -= 22;
            font.draw(batch, "Food before harvest: " + forecast.storedFood() + " / " + forecast.foodNeeded(), 20, y);
            y -= 22;
        }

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

        var population = engine.getPopulationStats();


        projection.setToOrtho2D(
                0, 0,
                Gdx.graphics.getWidth(),
                Gdx.graphics.getHeight()
        );

        batch.setProjectionMatrix(projection);
        batch.begin();

        float x = 20;
        float y = 112;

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

        double playbackRate = engine.getDesktopPlaybackRate();
        String playbackStatus = "RUNNING - " + engine.getSpeed() + "x selected";
        if (Double.isFinite(playbackRate)) {
            playbackStatus += String.format(Locale.ROOT, " | %.2fx actual", playbackRate);
        }
        font.draw(batch, engine.isPaused() ? "PAUSED" : playbackStatus, x, y - 22);

        font.setColor(Color.WHITE);

        font.draw(
                batch,
                "SPACE: Pause | 1-5: Speed | ESC: Menu",
                x, y - 44
        );

        font.draw(
                batch,
                "Alive: " + population.living() + " | Healthy: " + population.healthy() + " | Infected: " + population.infected()
                        + " | Dead: " + population.dead() + " | Zombies: " + population.zombies()
                        + " | Evacuated: " + population.evacuated() + " | Ticks: " + engine.getTickCount(),
                x, y - 66
        );

        var infrastructure = engine.getInfrastructure();
        font.draw(batch, "Cellular " + (infrastructure.isOperating(Service.CELLULAR) ? "up" : "down")
                + " | Grid " + (infrastructure.isOperating(Service.ELECTRICITY) ? "up" : "down")
                + " | Municipal water " + (infrastructure.isOperating(Service.WATER) ? "up" : "down"), x, y - 88);

        batch.end();
    }

    public void dispose() {
        batch.dispose();
        font.dispose();
    }
}
