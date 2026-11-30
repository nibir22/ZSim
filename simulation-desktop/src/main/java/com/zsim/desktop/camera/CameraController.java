package com.zsim.desktop.camera;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.MathUtils;

public final class CameraController extends InputAdapter {

    private static final float MOVEMENT_SPEED = 400f;
    private static final float MIN_ZOOM = 0.05f;
    private static final float MAX_ZOOM = 5f;

    private final OrthographicCamera camera;

    public CameraController(OrthographicCamera camera) {
        this.camera = camera;
    }

    public void update(float deltaTime) {

        float movement =
                MOVEMENT_SPEED * camera.zoom * deltaTime;

        if (Gdx.input.isKeyPressed(Input.Keys.W)
                || Gdx.input.isKeyPressed(Input.Keys.UP)) {
            camera.position.y += movement;
        }

        if (Gdx.input.isKeyPressed(Input.Keys.S)
                || Gdx.input.isKeyPressed(Input.Keys.DOWN)) {
            camera.position.y -= movement;
        }

        if (Gdx.input.isKeyPressed(Input.Keys.A)
                || Gdx.input.isKeyPressed(Input.Keys.LEFT)) {
            camera.position.x -= movement;
        }

        if (Gdx.input.isKeyPressed(Input.Keys.D)
                || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) {
            camera.position.x += movement;
        }

        camera.update();
    }

    @Override
    public boolean scrolled(float amountX, float amountY) {

        camera.zoom *= (float) Math.pow(1.15, amountY);

        camera.zoom = MathUtils.clamp(
                camera.zoom,
                MIN_ZOOM,
                MAX_ZOOM
        );

        camera.update();

        return true;
    }
}
