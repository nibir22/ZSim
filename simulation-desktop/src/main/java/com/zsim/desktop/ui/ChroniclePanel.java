package com.zsim.desktop.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Align;
import com.zsim.core.components.HumanComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.PopulationChronicle;
import com.zsim.core.events.SimulationEvent;
import com.zsim.core.simulation.SimulationEngine;

import java.util.List;
import java.util.Locale;

public final class ChroniclePanel {

    private static final float ROW_HEIGHT = 35;
    private static final float INSET = 18;
    private static final Color PANEL = Color.valueOf("20262C");
    private static final Color ROW = Color.valueOf("303940");
    private static final Color LINK = Color.valueOf("A4C8DC");

    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final Matrix4 projection = new Matrix4();
    private final Rectangle panel = new Rectangle();
    private final Rectangle previous = new Rectangle();
    private final Rectangle next = new Rectangle();

    private boolean open;
    private long day;
    private long lastRefresh;
    private int scroll;
    private List<SimulationEvent> highlights = List.of();
    private PopulationChronicle.DailyRecord census;

    public boolean isOpen() {
        return open;
    }

    public void toggle(SimulationEngine engine) {
        open = !open;
        if (open) {
            selectDay(engine, engine.getClock().getDay());
        }
    }

    public void reset() {
        open = false;
        highlights = List.of();
        census = null;
    }

    public boolean scroll(float amount) {
        if (!open) {
            return false;
        }
        scroll = Math.clamp(scroll + (int) Math.signum(amount), 0,
                Math.max(0, highlights.size() - visibleRows()));
        return true;
    }

    public Entity click(SimulationEngine engine, float x, float screenY) {
        layout();
        float y = Gdx.graphics.getHeight() - screenY;
        if (previous.contains(x, y) && day > 1) {
            selectDay(engine, day - 1);
            return null;
        }
        if (next.contains(x, y) && day < engine.getClock().getDay()) {
            selectDay(engine, day + 1);
            return null;
        }

        float offset = rowsTop() - y;
        int row = (int) (offset / ROW_HEIGHT);
        if (!panel.contains(x, y) || offset < 0 || row >= visibleRows() || scroll + row >= highlights.size()) {
            return null;
        }

        for (long id : highlights.get(scroll + row).involvedAgents()) {
            Entity actor = engine.getWorld().getRecordedEntity(id).orElse(null);
            if (actor != null && actor.hasComponent(HumanComponent.class)) {
                open = false;
                return actor;
            }
        }
        return null;
    }

    public void render(SimulationEngine engine) {
        if (!open) {
            return;
        }

        if (System.nanoTime() - lastRefresh > 1_000_000_000L) {
            refresh(engine);
        }
        layout();
        scroll = Math.min(scroll, Math.max(0, highlights.size() - visibleRows()));
        projection.setToOrtho2D(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        shapes.setProjectionMatrix(projection);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(PANEL);
        shapes.rect(panel.x, panel.y, panel.width, panel.height);
        shapes.setColor(ROW);
        shapes.rect(previous.x, previous.y, previous.width, previous.height);
        shapes.rect(next.x, next.y, next.width, next.height);
        int end = Math.min(highlights.size(), scroll + visibleRows());
        for (int i = scroll; i < end; i++) {
            shapes.rect(panel.x + INSET, rowsTop() - (i - scroll + 1) * ROW_HEIGHT + 3,
                    panel.width - INSET * 2, ROW_HEIGHT - 4);
        }
        shapes.end();

        batch.setProjectionMatrix(projection);
        batch.begin();
        float x = panel.x + INSET;
        float top = panel.y + panel.height;
        font.setColor(Color.WHITE);
        font.draw(batch, "Outbreak chronicle  ·  Day " + day, x, top - 16);
        font.setColor(day > 1 ? LINK : Color.GRAY);
        font.draw(batch, "Previous", previous.x + 8, previous.y + 17);
        font.setColor(day < engine.getClock().getDay() ? LINK : Color.GRAY);
        font.draw(batch, "Next", next.x + 8, next.y + 17);
        font.setColor(Color.LIGHT_GRAY);
        if (census != null) {
            font.draw(batch, "At start of day   " + census.living() + " living  ·  " + census.infected()
                    + " infected  ·  " + census.zombies() + " active zombies  ·  " + census.evacuated()
                    + " evacuated", x, top - 46);
        }
        font.draw(batch, "Major events  |  Click an event to inspect a participant", x, top - 68);
        if (highlights.isEmpty()) {
            font.draw(batch, "No major events recorded for this day.", x, rowsTop() - 10);
        }

        for (int i = scroll; i < end; i++) {
            SimulationEvent event = highlights.get(i);
            float y = rowsTop() - (i - scroll) * ROW_HEIGHT - 10;
            long time = event.time();
            font.setColor(Color.LIGHT_GRAY);
            font.draw(batch, String.format(Locale.ROOT, "%02d:%02d", time / 3600 % 24, time / 60 % 60), x + 7, y);
            font.setColor(event.involvedAgents().isEmpty() ? Color.WHITE : LINK);
            String description = event.description();
            font.draw(batch, description, x + 68, y, 0, description.length(),
                    panel.width - 112, Align.left, false, "...");
        }
        font.setColor(Color.LIGHT_GRAY);
        font.draw(batch, "Scroll for more  |  C or Esc to close", x, panel.y + 25);
        batch.end();
    }

    private void selectDay(SimulationEngine engine, long newDay) {
        day = newDay;
        scroll = 0;
        refresh(engine);
    }

    private void refresh(SimulationEngine engine) {
        lastRefresh = System.nanoTime();
        highlights = engine.getChronicle().getHighlights(day);
        census = engine.getPopulationChronicle().getRecords().stream()
                .filter(record -> record.day() == day).findFirst().orElse(null);
    }

    private int visibleRows() {
        return Math.max(1, (int) ((panel.height - 125) / ROW_HEIGHT));
    }

    private float rowsTop() {
        return panel.y + panel.height - 91;
    }

    private void layout() {
        float width = Math.min(780, Gdx.graphics.getWidth() - 32);
        float height = Math.min(650, Gdx.graphics.getHeight() - 40);
        panel.set((Gdx.graphics.getWidth() - width) / 2, (Gdx.graphics.getHeight() - height) / 2,
                width, height);
        previous.set(panel.x + width - 162, panel.y + height - 38, 78, 24);
        next.set(panel.x + width - 77, panel.y + height - 38, 60, 24);
    }

    public void dispose() {
        batch.dispose();
        font.dispose();
        shapes.dispose();
    }
}
