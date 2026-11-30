package com.zsim.desktop.rendering;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;

import java.util.List;

public final class AgentRenderer {

    private final ShapeRenderer renderer = new ShapeRenderer();

    private static final Color HUMAN =
            Color.valueOf("72C5F5");

    private static final Color INFECTED =
            Color.valueOf("EACA63");

    private static final Color DEAD =
            Color.valueOf("555555");

    public void render(
            List<Entity> humans,
            OrthographicCamera camera,
            Entity selected,
            double tileSize
    ) {

        renderer.setProjectionMatrix(camera.combined);

        float radius = Math.max(0.45f, camera.zoom * 3f);

        float halfWidth =
                camera.viewportWidth * camera.zoom / 2;

        float halfHeight =
                camera.viewportHeight * camera.zoom / 2;

        renderer.begin(ShapeRenderer.ShapeType.Filled);

        for (Entity human : humans) {

            PositionComponent position = human
                    .getComponent(PositionComponent.class)
                    .orElseThrow();

            float x = (float) position.x();
            float y = (float) position.y();

            if (x < camera.position.x - halfWidth - radius
                    || x > camera.position.x + halfWidth + radius
                    || y < camera.position.y - halfHeight - radius
                    || y > camera.position.y + halfHeight + radius) {
                continue;
            }

            HealthComponent health = human
                    .getComponent(HealthComponent.class)
                    .orElseThrow();

            renderer.setColor(Color.BLACK);
            renderer.circle(x, y, radius + camera.zoom, 10);

            if (!health.isAlive()) {
                renderer.setColor(DEAD);
            } else if (health.isInfected()) {
                renderer.setColor(INFECTED);
            } else {
                renderer.setColor(HUMAN);
            }

            renderer.circle(x, y, radius, 10);
        }

        renderer.end();

        if (selected != null) {
            renderSelection(selected, radius, camera.zoom, tileSize);
        }
    }

    private void renderSelection(
            Entity human,
            float radius,
            float zoom,
            double tileSize
    ) {

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElseThrow();

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElseThrow();

        renderer.begin(ShapeRenderer.ShapeType.Line);

        renderer.setColor(Color.WHITE);

        renderer.circle(
                (float) position.x(),
                (float) position.y(),
                radius + 4 * zoom,
                20
        );

        if (movement.hasDestination()) {

            renderer.setColor(HUMAN);

            NavigationComponent navigation = human
                    .getComponent(NavigationComponent.class)
                    .orElseThrow();

            float lastX = (float) position.x();
            float lastY = (float) position.y();

            for (var point : navigation.getRemainingPath()) {

                float nextX = (float) (
                        (point.x() + 0.5) * tileSize
                );

                float nextY = (float) (
                        (point.y() + 0.5) * tileSize
                );

                renderer.line(lastX, lastY, nextX, nextY);

                lastX = nextX;
                lastY = nextY;
            }

            renderer.line(
                    lastX,
                    lastY,
                    (float) movement.getDestinationX(),
                    (float) movement.getDestinationY()
            );
        }

        renderer.end();
    }

    public void dispose() {
        renderer.dispose();
    }
}
