package com.zsim.desktop.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.skills.SkillType;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;

public final class AgentInspectorRenderer {

    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final Matrix4 projection = new Matrix4();

    private static final float PANEL_WIDTH = 300;

    private enum Page {
        OVERVIEW,
        PERSONALITY,
        SKILLS
    }

    private Page page = Page.OVERVIEW;

    private Entity previousSelection;

    private float x;
    private float y;

    public void render(Entity human, boolean following) {

        if (human == null) {
            previousSelection = null;
            return;
        }

        if (human != previousSelection) {
            page = Page.OVERVIEW;
            previousSelection = human;
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.I)) {

            Page[] pages = Page.values();

            page = pages[
                    (page.ordinal() + 1) % pages.length
            ];
        }

        float screenWidth = Gdx.graphics.getWidth();
        float screenHeight = Gdx.graphics.getHeight();

        projection.setToOrtho2D(
                0, 0, screenWidth, screenHeight
        );

        float panelX = screenWidth - PANEL_WIDTH - 10;

        x = panelX + 12;
        y = screenHeight - 30;

        shapes.setProjectionMatrix(projection);
        shapes.begin(ShapeRenderer.ShapeType.Filled);

        shapes.setColor(0.07f, 0.10f, 0.12f, 1f);

        shapes.rect(
                panelX,
                10,
                PANEL_WIDTH,
                screenHeight - 20
        );

        shapes.end();

        HumanComponent identity = human
                .getComponent(HumanComponent.class)
                .orElseThrow();

        batch.setProjectionMatrix(projection);
        batch.begin();

        heading(identity.getFullName());

        line("Agent #" + human.getId()
                + " | Age: " + identity.age());

        font.setColor(Color.YELLOW);

        line("I: Change page | " + page.name());

        space();

        switch (page) {

            case OVERVIEW ->
                    renderOverview(human, following);

            case PERSONALITY ->
                    renderPersonality(human);

            case SKILLS ->
                    renderSkills(human);
        }

        batch.end();
    }

    private void renderOverview(
            Entity human,
            boolean following
    ) {

        HealthComponent health = human
                .getComponent(HealthComponent.class)
                .orElseThrow();

        NeedsComponent needs = human
                .getComponent(NeedsComponent.class)
                .orElseThrow();

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElseThrow();

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElseThrow();

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElseThrow();

        heading("GENERAL");

        line("Home: #" + residence.buildingId());
        line("Health: " + format(health.getHealth()));
        line("Infected: " + health.isInfected());

        space();
        heading("NEEDS");

        line("Hunger: " + format(needs.getHunger()) + "%");
        line("Thirst: " + format(needs.getThirst()) + "%");
        line("Fatigue: " + format(needs.getFatigue()) + "%");

        space();
        heading("MOVEMENT");

        line("Speed: " + format(movement.getSpeed()) + " m/s");

        line("Position: " + format(position.x())
                + ", " + format(position.y()));

        line(movement.hasDestination()
                ? "Action: Wandering"
                : "Action: Idle");

        space();

        font.setColor(following ? Color.LIME : Color.YELLOW);

        line(following
                ? "F: Stop following"
                : "F: Follow agent");

        space();

        TraitComponent traits = human
                .getComponent(TraitComponent.class)
                .orElse(null);

        if (traits != null) {

            heading("CHARACTER");

            line("Traits: " + traits.size());
            line("Press I for more information.");
        }
    }

    private void renderPersonality(Entity human) {

        PersonalityComponent personality = human
                .getComponent(PersonalityComponent.class)
                .orElse(null);

        TraitComponent traits = human
                .getComponent(TraitComponent.class)
                .orElse(null);

        heading("PERSONALITY");

        if (personality != null) {

            for (PersonalityAttribute attribute :
                    PersonalityAttribute.values()) {

                double value = personality.get(attribute);

                line(displayName(attribute.name())
                        + ": "
                        + Math.round(value * 100)
                        + "%");
            }
        }

        space();
        heading("TRAITS");

        if (traits == null || traits.size() == 0) {

            line("No special traits.");

        } else {

            for (var trait : traits.getTraits()) {
                line(trait.name());
            }
        }
    }

    private void renderSkills(Entity human) {

        SkillComponent skills = human
                .getComponent(SkillComponent.class)
                .orElse(null);

        heading("SKILLS");

        if (skills == null) {
            line("No skill information.");
            return;
        }

        SkillType[] types = SkillType.values();

        Arrays.sort(
                types,
                Comparator.comparingDouble(
                        skills::getLevel
                ).reversed()
        );

        for (SkillType skill : types) {

            line(displayName(skill.name())
                    + ": "
                    + format(skills.getLevel(skill)));
        }
    }

    private void heading(String text) {

        font.setColor(Color.SKY);
        font.draw(batch, text, x, y);
        y -= 25;

        font.setColor(Color.WHITE);
    }

    private void line(String text) {

        if (y >= 30) {
            font.draw(batch, text, x, y);
        }

        y -= 21;
        font.setColor(Color.WHITE);
    }

    private void space() {
        y -= 12;
    }

    private String format(double value) {
        return String.format(
                Locale.ROOT, "%.1f", value
        );
    }

    private String displayName(String name) {

        String text = name
                .toLowerCase(Locale.ROOT)
                .replace('_', ' ');

        return Character.toUpperCase(text.charAt(0))
                + text.substring(1);
    }

    public void dispose() {
        batch.dispose();
        font.dispose();
        shapes.dispose();
    }
}
