package com.zsim.desktop.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.zsim.core.components.HealthComponent;
import com.zsim.core.components.HumanComponent;
import com.zsim.core.components.ZombieComponent;
import com.zsim.core.entities.Entity;

import java.util.ArrayList;
import java.util.List;

public final class FeaturedRoster {

    private static final int ROW_HEIGHT = 28;
    private static final int HEADER_HEIGHT = 60;
    private static final Color BACKGROUND = Color.valueOf("20262C");
    private static final Color ROW = Color.valueOf("303940");
    private static final Color SELECTED = Color.valueOf("486155");

    private final List<Entity> entries = new ArrayList<>();
    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final Matrix4 projection = new Matrix4();
    private boolean open;
    private int scroll;

    public void toggleEntry(Entity human) {
        if (!entries.remove(human)) {
            entries.add(human);
        }
    }

    public boolean contains(Entity human) {
        return entries.contains(human);
    }

    public void toggleOpen() {
        open = !open;
    }

    public boolean isOpen() {
        return open;
    }

    public void reset() {
        entries.clear();
        scroll = 0;
        open = false;
    }

    public boolean scroll(float amount) {
        if (!open) {
            return false;
        }
        scroll = Math.clamp(scroll + (int) Math.signum(amount), 0,
                Math.max(0, entries.size() - visibleRows()));
        return true;
    }

    public Entity clickedEntry() {
        float x = Gdx.input.getX();
        float y = Gdx.input.getY() - top() - HEADER_HEIGHT;
        if (x < left() || x >= left() + width() || y < 0) {
            return null;
        }
        int row = (int) (y / ROW_HEIGHT);
        int index = scroll + row;
        return row < visibleRows() && index < entries.size() ? entries.get(index) : null;
    }

    public void render(Entity selection) {
        if (!open) {
            return;
        }

        int rows = visibleRows();
        scroll = Math.min(scroll, Math.max(0, entries.size() - rows));
        int end = Math.min(entries.size(), scroll + rows);
        float left = left();
        float width = width();
        float screenTop = Gdx.graphics.getHeight() - top();
        float height = HEADER_HEIGHT + rows * ROW_HEIGHT + 8;
        projection.setToOrtho2D(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());

        shapes.setProjectionMatrix(projection);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(BACKGROUND);
        shapes.rect(left, screenTop - height, width, height);
        for (int index = scroll; index < end; index++) {
            float y = screenTop - HEADER_HEIGHT - (index - scroll + 1) * ROW_HEIGHT;
            shapes.setColor(entries.get(index) == selection ? SELECTED : ROW);
            shapes.rect(left + 8, y + 2, width - 16, ROW_HEIGHT - 3);
        }
        shapes.end();

        batch.setProjectionMatrix(projection);
        batch.begin();
        font.setColor(Color.WHITE);
        font.draw(batch, "Featured strangers (" + entries.size() + ")", left + 14, screenTop - 14);
        font.setColor(Color.LIGHT_GRAY);
        font.draw(batch, "Click to inspect  |  Scroll for more  |  O to close", left + 14, screenTop - 36);
        if (entries.isEmpty()) {
            font.draw(batch, "Select an agent and press P to feature them.", left + 14, screenTop - 70);
        }
        for (int index = scroll; index < end; index++) {
            Entity human = entries.get(index);
            float y = screenTop - HEADER_HEIGHT - (index - scroll) * ROW_HEIGHT - 6;
            String name = human.getComponent(HumanComponent.class).orElseThrow().getFullName();
            String text = name + "  #" + human.getId() + "  |  " + status(human);
            font.draw(batch, text, left + 14, y, 0, text.length(),
                    width - 28, com.badlogic.gdx.utils.Align.left, false, "...");
        }
        batch.end();
    }

    private String status(Entity human) {
        ZombieComponent zombie = human.getComponent(ZombieComponent.class).orElse(null);
        if (zombie != null) {
            return zombie.isActive() ? "Reanimated" : "Zombie destroyed";
        }
        return human.getComponent(HealthComponent.class).map(HealthComponent::isAlive)
                .orElse(false) ? "Alive" : "Deceased";
    }

    private int visibleRows() {
        int available = (Gdx.graphics.getHeight() - top() * 2 - HEADER_HEIGHT - 8) / ROW_HEIGHT;
        return Math.max(1, Math.min(12, Math.min(available, entries.size())));
    }

    private int top() {
        return Math.min(70, Gdx.graphics.getHeight() / 8);
    }

    private float left() {
        return (Gdx.graphics.getWidth() - width()) / 2;
    }

    private float width() {
        return Math.min(440, Gdx.graphics.getWidth() - 20);
    }

    public void dispose() {
        batch.dispose();
        font.dispose();
        shapes.dispose();
    }
}
