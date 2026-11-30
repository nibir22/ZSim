package com.zsim.desktop;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;

import com.zsim.core.content.ScenarioConfig;

import com.zsim.desktop.screens.MainMenuScreen;
import com.zsim.desktop.screens.SimulationSetupScreen;
import com.zsim.desktop.screens.SimulationScreen;
import com.zsim.desktop.ui.UISkinFactory;

public final class ZSimApplication extends Game {

    private Skin skin;
    private Screen pendingScreen;

    @Override
    public void create() {

        skin = UISkinFactory.create();

        setScreen(new MainMenuScreen(this));
    }

    public Skin getSkin() {
        return skin;
    }

    public void showMainMenu() {
        requestScreen(new MainMenuScreen(this));
    }

    public void showSimulationSetup() {
        requestScreen(new SimulationSetupScreen(this));
    }

    public void startSimulation(ScenarioConfig scenario) {
        requestScreen(new SimulationScreen(this, scenario));
    }

    private void requestScreen(Screen next) {

        if (pendingScreen != null) {
            pendingScreen.dispose();
        }

        pendingScreen = next;
    }

    @Override
    public void render() {

        super.render();

        if (pendingScreen != null) {

            Screen previous = getScreen();
            Screen next = pendingScreen;

            pendingScreen = null;

            setScreen(next);

            if (previous != null) {
                previous.dispose();
            }
        }
    }

    @Override
    public void dispose() {

        Screen current = getScreen();

        setScreen(null);

        if (current != null) {
            current.dispose();
        }

        if (pendingScreen != null) {
            pendingScreen.dispose();
        }

        if (skin != null) {
            skin.dispose();
        }
    }
}
