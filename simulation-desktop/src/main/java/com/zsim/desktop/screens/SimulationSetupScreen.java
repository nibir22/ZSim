package com.zsim.desktop.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

import com.zsim.core.content.ContentLoader;
import com.zsim.core.content.ScenarioConfig;
import com.zsim.desktop.ZSimApplication;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;

public final class SimulationSetupScreen extends ScreenAdapter {

    private final ZSimApplication game;
    private final Stage stage;

    private TextField seedField;
    private TextField ageField;
    private Label errorLabel;

    private final List<ScenarioConfig> scenarios;
    private int selectedScenarioIndex;

    public SimulationSetupScreen(ZSimApplication game) {

        this.game = game;

        this.stage = new Stage(new ScreenViewport());

        ContentLoader loader =
                new ContentLoader(Path.of("content"));

        scenarios = List.of(
                loader.loadScenario("scenarios/default.json"),
                loader.loadScenario("scenarios/harlow_county_preview.json"),
                loader.loadScenario("scenarios/harlow_county.json"),
                loader.loadScenario("scenarios/harlow_county_full.json")
        );

        buildUI();
    }

    private void buildUI() {

        Skin skin = game.getSkin();

        Table root = new Table();

        root.setFillParent(true);
        stage.addActor(root);

        Label title = new Label("New Simulation", skin);
        title.setFontScale(2f);

        root.add(title)
                .colspan(2).padBottom(40).row();

        root.add(new Label("World map", skin))
                .left().pad(12);

        TextButton mapPicker = new TextButton(scenarioLabel(), skin);
        root.add(mapPicker).left().pad(12).row();
        mapPicker.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                selectedScenarioIndex = (selectedScenarioIndex + 1) % scenarios.size();
                mapPicker.setText(scenarioLabel());
            }
        });

        seedField = new TextField(
                Long.toString(selectedScenario().seed()),
                skin
        );

        TextButton randomSeed =
                new TextButton("Random", skin);

        Table seedControls = new Table();

        seedControls.add(seedField)
                .width(220).height(38).padRight(8);

        seedControls.add(randomSeed)
                .width(90).height(38);

        root.add(new Label("World seed", skin))
                .left().pad(12);

        root.add(seedControls)
                .left().pad(12).row();

        ageField = new TextField(
                Integer.toString(selectedScenario().outbreakAge()),
                skin
        );

        root.add(new Label("Outbreak age (days)", skin))
                .left().pad(12);

        root.add(ageField)
                .width(120).height(38)
                .left().pad(12).row();

        Table presets = new Table();

        addPreset(presets, skin, "Day 0", 0);
        addPreset(presets, skin, "Day 7", 7);
        addPreset(presets, skin, "Day 14", 14);
        addPreset(presets, skin, "Day 30", 30);
        addPreset(presets, skin, "Day 100", 100);

        root.add(presets)
                .colspan(2).pad(20).row();

        errorLabel = new Label("", skin);
        errorLabel.setColor(1f, 0.4f, 0.4f, 1f);

        root.add(errorLabel)
                .colspan(2).pad(12).row();

        TextButton back =
                new TextButton("Back", skin);

        TextButton start =
                new TextButton("Start Simulation", skin);

        root.add(back)
                .width(150).height(48).pad(8);

        root.add(start)
                .width(200).height(48).pad(8);

        randomSeed.addListener(new ChangeListener() {

            @Override
            public void changed(
                    ChangeEvent event,
                    Actor actor
            ) {
                seedField.setText(
                        Long.toString(new Random().nextLong())
                );
            }
        });

        back.addListener(new ChangeListener() {

            @Override
            public void changed(
                    ChangeEvent event,
                    Actor actor
            ) {
                game.showMainMenu();
            }
        });

        start.addListener(new ChangeListener() {

            @Override
            public void changed(
                    ChangeEvent event,
                    Actor actor
            ) {
                startSimulation();
            }
        });
    }

    private void addPreset(
            Table table,
            Skin skin,
            String name,
            int age
    ) {

        TextButton button =
                new TextButton(name, skin);

        button.addListener(new ChangeListener() {

            @Override
            public void changed(
                    ChangeEvent event,
                    Actor actor
            ) {
                ageField.setText(
                        Integer.toString(age)
                );
            }
        });

        table.add(button)
                .width(75).height(35).pad(4);
    }

    private ScenarioConfig selectedScenario() {
        return scenarios.get(selectedScenarioIndex);
    }

    private String scenarioLabel() {
        ScenarioConfig scenario = selectedScenario();
        return scenario.name() + " (" + scenario.targetPopulation() + " agents)";
    }

    private void startSimulation() {

        try {

            long seed = Long.parseLong(
                    seedField.getText().trim()
            );

            int age = Integer.parseInt(
                    ageField.getText().trim()
            );

            if (age < 0 || age > 3650) {

                errorLabel.setText(
                        "Outbreak age must be between 0 and 3650."
                );

                return;
            }

            ScenarioConfig selectedScenario = selectedScenario();
            ScenarioConfig scenario = new ScenarioConfig(
                    selectedScenario.name(),
                    selectedScenario.mapFile(),
                    selectedScenario.buildingTemplatesFile(),
                    selectedScenario.lootTablesFile(),
                    seed,
                    age,
                    selectedScenario.targetPopulation()
            );

            game.startSimulation(scenario);

        } catch (NumberFormatException exception) {

            errorLabel.setText(
                    "Please enter a valid seed and outbreak age."
            );
        }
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
