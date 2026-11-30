package com.zsim.desktop.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;

import com.zsim.core.content.ContentLoader;
import com.zsim.core.content.ScenarioConfig;
import com.zsim.core.entities.Entity;
import com.zsim.core.simulation.SimulationEngine;
import com.zsim.core.world.WorldInitializer;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.definitions.WorldDefinition;
import com.zsim.core.world.providers.JsonWorldProvider;

import com.zsim.desktop.ZSimApplication;
import com.zsim.desktop.camera.CameraController;
import com.zsim.desktop.input.BuildingSelector;
import com.zsim.desktop.rendering.WorldRenderer;
import com.zsim.desktop.ui.HudRenderer;

import com.zsim.core.components.PositionComponent;
import com.zsim.core.population.PopulationGenerator;
import com.zsim.core.world.buildings.BuildingTemplateRegistry;
import com.zsim.desktop.rendering.AgentRenderer;
import com.zsim.desktop.input.AgentSelector;
import com.zsim.desktop.ui.AgentInspectorRenderer;

import com.zsim.core.population.CharacterGenerator;

import java.nio.file.Path;
import java.util.Random;

public final class SimulationScreen extends ScreenAdapter {

    private final ZSimApplication game;
    private final ScenarioConfig scenario;

    private final OrthographicCamera camera;
    private final CameraController cameraController;

    private final WorldRenderer worldRenderer;
    private final HudRenderer hudRenderer;
    private final BuildingSelector buildingSelector;

    private final WorldInitializer worldInitializer;
    private final WorldDefinition worldDefinition;

    private final Random seedRandom = new Random();

    private WorldState world;
    private SimulationEngine engine;

    private Entity selectedBuilding;
    private Entity selectedHuman;

    private boolean followingHuman;

    private final AgentRenderer agentRenderer;
    private final AgentSelector agentSelector;
    private final AgentInspectorRenderer agentInspector;

    private final PopulationGenerator populationGenerator;
    private final CharacterGenerator characterGenerator;

    private static final int TARGET_POPULATION = 250;

    public SimulationScreen(
            ZSimApplication game,
            ScenarioConfig scenario
    ) {

        this.game = game;
        this.scenario = scenario;

        ContentLoader loader =
                new ContentLoader(Path.of("content"));

        worldDefinition = new JsonWorldProvider(
                loader,
                scenario.mapFile()
        ).createWorld();

        BuildingTemplateRegistry registry =
                loader.loadBuildingTemplates(
                        scenario.buildingTemplatesFile(),
                        scenario.lootTablesFile()
                );

        worldInitializer = new WorldInitializer(registry);

        populationGenerator = new PopulationGenerator(registry);

        characterGenerator = new CharacterGenerator(
                loader.loadTraits("traits/default.json")
        );

        worldRenderer = new WorldRenderer();
        hudRenderer = new HudRenderer();
        buildingSelector = new BuildingSelector();

        agentRenderer = new AgentRenderer();
        agentSelector = new AgentSelector();
        agentInspector = new AgentInspectorRenderer();

        camera = new OrthographicCamera(
                Gdx.graphics.getWidth(),
                Gdx.graphics.getHeight()
        );

        cameraController = new CameraController(camera);

        generateWorld(scenario.seed());
        centerCamera();
    }

    private void generateWorld(long seed) {

        world = worldInitializer.initialize(
                worldDefinition,
                seed,
                scenario.outbreakAge()
        );

        int population = populationGenerator.generate(
                world, TARGET_POPULATION
        );

        characterGenerator.generate(world);

        System.out.println("Generated humans: " + population);

        engine = new SimulationEngine(
                world,
                scenario.outbreakAge()
        );

        selectedBuilding = null;
        selectedHuman = null;
        followingHuman = false;

        System.out.println(
                "Generated world with seed: " + seed
        );
    }

    private void centerCamera() {

        camera.position.set(
                (float) world.getTileMap().getWorldWidth() / 2,
                (float) world.getTileMap().getWorldHeight() / 2,
                0
        );

        camera.zoom = 1.5f;
        camera.update();
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(cameraController);
    }

    @Override
    public void render(float delta) {

        cameraController.update(delta);

        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            game.showMainMenu();
            return;
        }

        handleInput();

        engine.update(delta);

        if (followingHuman && selectedHuman != null) {

            PositionComponent position = selectedHuman
                    .getComponent(PositionComponent.class)
                    .orElseThrow();

            camera.position.set(
                    (float) position.x(),
                    (float) position.y(),
                    0
            );

            camera.update();
        }

        ScreenUtils.clear(0.08f, 0.10f, 0.12f, 1f);

        worldRenderer.render(
                world,
                camera,
                selectedBuilding
        );

        agentRenderer.render(
                engine.getHumans(),
                camera,
                selectedHuman,
                world.getTileMap().getTileSize()
        );

        hudRenderer.render(world, selectedBuilding);

        agentInspector.render(
                selectedHuman,
                followingHuman
        );

        hudRenderer.renderSimulationStatus(engine);
    }

    private void handleInput() {

        if (Gdx.input.isKeyJustPressed(Input.Keys.F)
                && selectedHuman != null) {
            followingHuman = !followingHuman;
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.H)
                || Gdx.input.isKeyPressed(Input.Keys.W)
                || Gdx.input.isKeyPressed(Input.Keys.A)
                || Gdx.input.isKeyPressed(Input.Keys.S)
                || Gdx.input.isKeyPressed(Input.Keys.D)
                || Gdx.input.isKeyPressed(Input.Keys.UP)
                || Gdx.input.isKeyPressed(Input.Keys.DOWN)
                || Gdx.input.isKeyPressed(Input.Keys.LEFT)
                || Gdx.input.isKeyPressed(Input.Keys.RIGHT)) {

            followingHuman = false;
        }


        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
            engine.togglePaused();
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) {
            engine.setSpeed(1);
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) {
            engine.setSpeed(2);
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_3)) {
            engine.setSpeed(5);
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_4)) {
            engine.setSpeed(10);
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_5)) {
            engine.setSpeed(50);
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.R)) {
            generateWorld(seedRandom.nextLong());
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.T)) {
            generateWorld(scenario.seed());
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.H)) {
            centerCamera();
        }

        if (Gdx.input.isButtonJustPressed(
                Input.Buttons.LEFT)) {

            Vector3 position = new Vector3(
                    Gdx.input.getX(),
                    Gdx.input.getY(),
                    0
            );

            camera.unproject(position);

            followingHuman = false;

            boolean buildingOnly =
                    Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
                    || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);

            selectedHuman = buildingOnly
                    ? null
                    : agentSelector.select(
                            engine.getHumans(),
                            position.x,
                            position.y,
                            camera.zoom * 7
                    ).orElse(null);

            if (selectedHuman != null) {
                selectedBuilding = null;
            } else {
                selectedBuilding = buildingSelector.select(
                        world,
                        position.x,
                        position.y
                ).orElse(null);
            }
        }
    }

    @Override
    public void resize(int width, int height) {

        camera.viewportWidth = width;
        camera.viewportHeight = height;
        camera.update();
    }

    @Override
    public void dispose() {

        worldRenderer.dispose();
        hudRenderer.dispose();

        agentRenderer.dispose();
        agentInspector.dispose();
    }
}
