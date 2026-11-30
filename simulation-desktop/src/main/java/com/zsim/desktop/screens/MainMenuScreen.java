package com.zsim.desktop.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

import com.zsim.desktop.ZSimApplication;

public final class MainMenuScreen extends ScreenAdapter {

    private final ZSimApplication game;
    private final Stage stage;

    public MainMenuScreen(ZSimApplication game) {

        this.game = game;
        this.stage = new Stage(new ScreenViewport());

        buildUI();
    }

    private void buildUI() {

        Skin skin = game.getSkin();

        Table root = new Table();

        root.setFillParent(true);
        stage.addActor(root);

        Label title = new Label("Z S I M", skin);
        title.setFontScale(4f);

        Label subtitle = new Label(
                "Emergent Civilization & Zombie Simulation",
                skin
        );

        TextButton newSimulation =
                new TextButton("New Simulation", skin);

        TextButton loadSimulation =
                new TextButton("Load Simulation", skin);

        TextButton settings =
                new TextButton("Settings", skin);

        TextButton exit =
                new TextButton("Exit", skin);

        loadSimulation.setDisabled(true);
        settings.setDisabled(true);

        newSimulation.addListener(event -> {

            if (event instanceof
                    com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent) {

                game.showSimulationSetup();
            }

            return false;
        });

        exit.addListener(event -> {

            if (event instanceof
                    com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent) {

                Gdx.app.exit();
            }

            return false;
        });

        root.add(title).padBottom(20).row();
        root.add(subtitle).padBottom(60).row();

        root.add(newSimulation)
                .width(280).height(48).pad(6).row();

        root.add(loadSimulation)
                .width(280).height(48).pad(6).row();

        root.add(settings)
                .width(280).height(48).pad(6).row();

        root.add(exit)
                .width(280).height(48).pad(6).row();

        root.add(new Label(
                "Version 0.1.0 - Development Build",
                skin
        )).padTop(50);
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(stage);
    }

    @Override
    public void render(float delta) {

        ScreenUtils.clear(0.055f, 0.075f, 0.065f, 1);

        stage.act(delta);
        stage.draw();
    }

    @Override
    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    @Override
    public void dispose() {
        stage.dispose();
    }
}
