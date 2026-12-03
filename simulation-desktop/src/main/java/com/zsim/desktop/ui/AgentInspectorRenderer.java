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
import com.zsim.core.resources.ResourceType;
import com.zsim.core.survival.CarryingCapacity;
import com.zsim.core.survival.SupplyAssessment;
import com.zsim.core.world.WorldState;
import com.zsim.core.zombie.ZombieVariant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class AgentInspectorRenderer {

    private static final float PANEL_WIDTH = 390;
    private static final float ROW_HEIGHT = 23;
    private static final float HEADER_HEIGHT = 174;

    private static final Color BACKGROUND =
            Color.valueOf("20262C");

    private static final Color SURFACE =
            Color.valueOf("303940");

    private static final Color BORDER =
            Color.valueOf("46515B");

    private static final Color PRIMARY =
            Color.valueOf("DCE3E9");

    private static final Color SECONDARY =
            Color.valueOf("A0AEB9");

    private static final Color ACCENT =
            Color.valueOf("91B6CA");

    private static final Color GOOD =
            Color.valueOf("91AE82");

    private static final Color WARNING =
            Color.valueOf("D0AD73");

    private static final Color BAD =
            Color.valueOf("D17F75");

    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final Matrix4 projection = new Matrix4();

    private enum Page {

        BIO("Bio"),
        NEEDS("Needs"),
        HEALTH("Health"),
        SOCIAL("Social"),
        GEAR("Gear"),
        HOME("Home"),
        KNOWLEDGE("Knowledge"),
        LOG("Log"),
        AI("AI");

        private final String label;

        Page(String label) {
            this.label = label;
        }
    }

    private record Row(
            String text,
            Color color,
            Double value,
            Color barColor
    ) {
    }

    private final List<Row> rows = new ArrayList<>();

    private Page page = Page.BIO;

    private Entity previousSelection;

    private int scrollOffset;

    private int maximumScroll;

    private float panelX;
    private float panelWidth;
    private float screenHeight;

    public boolean isPointerOverPanel() {

        if (previousSelection == null) {
            return false;
        }

        float width = Math.min(
                PANEL_WIDTH,
                Gdx.graphics.getWidth() - 20
        );

        return Gdx.input.getX()
                >= Gdx.graphics.getWidth() - width - 10
                && Gdx.input.getY() >= 10
                && Gdx.input.getY()
                    <= Gdx.graphics.getHeight() - 10;
    }

    public boolean scroll(float amount) {

        if (!isPointerOverPanel()) {
            return false;
        }

        int direction = amount > 0 ? 1 : -1;

        int steps = Math.max(
                1,
                (int) Math.ceil(Math.abs(amount) * 3)
        );

        scrollOffset = Math.max(
                0,
                Math.min(
                        maximumScroll,
                        scrollOffset + direction * steps
                )
        );

        return true;
    }

    public void render(
            Entity human,
            boolean following,
            boolean featured,
            boolean interactive,
            WorldState world
    ) {

        if (human == null) {

            previousSelection = null;
            scrollOffset = 0;
            maximumScroll = 0;

            return;
        }

        if (human != previousSelection) {

            previousSelection = human;
            page = Page.BIO;
            scrollOffset = 0;
        }

        screenHeight = Gdx.graphics.getHeight();

        panelWidth = Math.min(
                PANEL_WIDTH,
                Gdx.graphics.getWidth() - 20
        );

        panelX = Gdx.graphics.getWidth()
                - panelWidth - 10;

        projection.setToOrtho2D(
                0,
                0,
                Gdx.graphics.getWidth(),
                screenHeight
        );

        if (interactive) {
            handleInput();
        }

        rows.clear();

        switch (page) {

            case BIO -> bio(human);
            case NEEDS -> needs(human);
            case HEALTH -> health(human);
            case SOCIAL -> social(human, world);
            case GEAR -> gear(human);
            case HOME -> home(human, world);
            case KNOWLEDGE -> knowledge(human, world);
            case LOG -> log(human);
            case AI -> ai(human);
        }

        int visibleRows = Math.max(
                1,
                (int) (
                    (screenHeight - HEADER_HEIGHT - 50)
                    / ROW_HEIGHT
                )
        );

        maximumScroll = Math.max(
                0,
                rows.size() - visibleRows
        );

        scrollOffset = Math.min(
                scrollOffset,
                maximumScroll
        );

        renderBackground(visibleRows);

        renderText(human, following, featured, visibleRows);
    }

    private void handleInput() {

        if (Gdx.input.isKeyJustPressed(Input.Keys.I)) {

            Page[] pages = Page.values();

            page = pages[
                    (page.ordinal() + 1) % pages.length
            ];

            scrollOffset = 0;
        }

        if (!Gdx.input.isButtonJustPressed(
                Input.Buttons.LEFT)) {

            return;
        }

        if (!isPointerOverPanel()) {
            return;
        }

        float mouseX = Gdx.input.getX();
        float mouseY = screenHeight - Gdx.input.getY();

        float width = (panelWidth - 28) / 3;

        for (Page candidate : Page.values()) {

            int index = candidate.ordinal();

            int col = index % 3;
            int row = index / 3;

            float x = panelX + 10 + col * (width + 4);
            float y = screenHeight - 106 - row * 26;

            if (mouseX >= x
                    && mouseX <= x + width
                    && mouseY >= y
                    && mouseY <= y + 23) {

                page = candidate;

                scrollOffset = 0;

                return;
            }
        }

        // Clickable scrolling controls.

        if (mouseY >= 16 && mouseY <= 40) {

            if (mouseX < panelX + panelWidth / 2) {

                scroll(-1);

            } else {

                scroll(1);
            }
        }
    }

    private void renderBackground(int visibleRows) {

        shapes.setProjectionMatrix(projection);

        shapes.begin(ShapeRenderer.ShapeType.Filled);

        shapes.setColor(BORDER);

        shapes.rect(
                panelX - 1,
                9,
                panelWidth + 2,
                screenHeight - 18
        );

        shapes.setColor(BACKGROUND);

        shapes.rect(
                panelX,
                10,
                panelWidth,
                screenHeight - 20
        );

        float width = (panelWidth - 28) / 3;

        for (Page candidate : Page.values()) {

            int col = candidate.ordinal() % 3;
            int row = candidate.ordinal() / 3;

            float x = panelX + 10 + col * (width + 4);
            float y = screenHeight - 106 - row * 26;

            shapes.setColor(
                    candidate == page
                            ? Color.valueOf("486155")
                            : SURFACE
            );

            shapes.rect(x, y, width, 23);
        }

        for (int i = 0; i < visibleRows; i++) {

            int index = scrollOffset + i;

            if (index >= rows.size()) {
                break;
            }

            Row row = rows.get(index);

            if (row.value() == null) {
                continue;
            }

            float x = panelX + 12;

            float y = screenHeight
                    - HEADER_HEIGHT
                    - 19
                    - i * ROW_HEIGHT;

            float availableWidth = panelWidth - 24;

            shapes.setColor(SURFACE);

            shapes.rect(x, y, availableWidth, 5);

            shapes.setColor(row.barColor());

            float fraction = (float) Math.max(
                    0,
                    Math.min(1, row.value() / 100)
            );

            shapes.rect(
                    x,
                    y,
                    availableWidth * fraction,
                    5
            );
        }

        shapes.setColor(BORDER);

        shapes.rect(
                panelX + 10,
                44,
                panelWidth - 20,
                1
        );

        shapes.setColor(SURFACE);

        shapes.rect(
                panelX + 10,
                16,
                panelWidth / 2 - 14,
                24
        );

        shapes.rect(
                panelX + panelWidth / 2 + 4,
                16,
                panelWidth / 2 - 14,
                24
        );

        shapes.end();
    }

    private void renderText(
            Entity human,
            boolean following,
            boolean featured,
            int visibleRows
    ) {

        HumanComponent identity = human
                .getComponent(HumanComponent.class)
                .orElseThrow();

        batch.setProjectionMatrix(projection);

        batch.begin();

        float x = panelX + 12;

        font.getData().setScale(1.25f);

        font.setColor(PRIMARY);

        font.draw(
                batch,
                identity.getFullName(),
                x,
                screenHeight - 20
        );

        font.getData().setScale(1f);

        font.setColor(SECONDARY);

        font.draw(
                batch,
                "Agent #" + human.getId()
                        + " | Age " + identity.age()
                        + (following ? " | FOLLOWING" : "")
                        + (featured ? " | FEATURED" : ""),
                x,
                screenHeight - 43
        );

        font.setColor(
                status(human).equals("Alive") ? GOOD : WARNING
        );

        font.draw(
                batch,
                status(human) + " | " + currentActivity(human),
                x,
                screenHeight - 63
        );

        float width = (panelWidth - 28) / 3;

        for (Page candidate : Page.values()) {

            int col = candidate.ordinal() % 3;
            int row = candidate.ordinal() / 3;

            font.setColor(
                    candidate == page ? Color.WHITE : SECONDARY
            );

            font.draw(
                    batch,
                    candidate.label,
                    panelX + 18 + col * (width + 4),
                    screenHeight - 88 - row * 26
            );
        }

        for (int i = 0; i < visibleRows; i++) {

            int index = scrollOffset + i;

            if (index >= rows.size()) {
                break;
            }

            Row row = rows.get(index);

            font.setColor(row.color());

            font.draw(
                    batch,
                    row.text(),
                    x,
                    screenHeight
                            - HEADER_HEIGHT
                            - i * ROW_HEIGHT
            );
        }

        font.setColor(SECONDARY);

        font.draw(
                batch,
                "Scroll up",
                panelX + 22,
                33
        );

        font.draw(
                batch,
                "Scroll down",
                panelX + panelWidth / 2 + 16,
                33
        );

        batch.end();
    }

    private String status(Entity human) {

        ZombieComponent zombie = human
                .getComponent(ZombieComponent.class)
                .orElse(null);

        if (zombie != null) {

            return zombie.isActive()
                    ? "Reanimated"
                    : "Destroyed";
        }

        return human.getComponent(HealthComponent.class)
                .map(health -> health.isAlive()
                        ? "Alive" : "Deceased")
                .orElse("Unknown");
    }

    private String currentActivity(Entity human) {

        if (human.hasComponent(FerryPassenger.class)) {
            return "On the lake ferry";
        }

        if (human.hasComponent(DrivingComponent.class)) {
            return "Driving";
        }
        if (human.hasComponent(RoadPassenger.class)) {
            return "Riding in a vehicle";
        }

        return human.getComponent(ActivityComponent.class)
                .map(activity ->
                        display(activity.getCurrentActivity().name()))
                .orElse("Idle");
    }

    private void heading(String text) {

        rows.add(new Row(text, ACCENT, null, null));
    }

    private void line(String text) {

        rows.add(new Row(text, PRIMARY, null, null));
    }

    private void muted(String text) {

        rows.add(new Row(text, SECONDARY, null, null));
    }

    private void space() {

        rows.add(new Row("", PRIMARY, null, null));
    }

    private void bar(
            String label,
            double value,
            Color color
    ) {

        bar(
                label,
                format(value) + "%",
                value,
                color
        );
    }

    private void bar(
            String label,
            String valueLabel,
            double value,
            Color color
    ) {

        rows.add(
                new Row(
                        label + ": " + valueLabel,
                        PRIMARY,
                        value,
                        color
                )
        );
    }

    private Color condition(double value) {

        return value < 30 ? BAD
                : value < 60 ? WARNING
                : GOOD;
    }

    private String format(double value) {

        return String.format(
                Locale.ROOT, "%.1f", value
        );
    }

    private String display(String value) {

        String result = value.replace('_', ' ')
                .toLowerCase(Locale.ROOT);

        return result.isEmpty()
                ? result
                : Character.toUpperCase(result.charAt(0))
                    + result.substring(1);
    }

    private String buildingName(
            WorldState world,
            long id
    ) {

        return world.getEntity(id)
                .flatMap(entity ->
                        entity.getComponent(BuildingComponent.class))
                .map(building ->
                        building.name() + " (#" + id + ")")
                .orElse("Building #" + id);
    }

    private void bio(Entity human) {

        heading("CORE ATTRIBUTES");

        human.getComponent(PsychologyComponent.class)
                .ifPresent(psychology -> {

                    bar(
                            "Nerve",
                            format(psychology.getNerve())
                                    + " / 10",
                            psychology.getNerve() * 10,
                            GOOD
                    );
                });

        human.getComponent(SkillComponent.class)
                .ifPresent(skills -> {

                    double fitness =
                            skills.getLevel(SkillType.FITNESS);

                    bar(
                            "Fitness",
                            format(1 + fitness * 0.09)
                                    + " / 10",
                            fitness,
                            GOOD
                    );
                });

        space();

        heading("BACKGROUND");

        human.getComponent(OccupationComponent.class)
                .ifPresent(occupation -> {

                    line(
                            "Occupation: "
                            + display(
                                    occupation.getOccupation().name()
                            )
                    );

                    line(
                            "Former job: "
                            + display(
                                    occupation.getOriginalOccupation()
                                            .name()
                            )
                    );
                });

        human.getComponent(HouseholdComponent.class)
                .ifPresent(household -> {

                    line("Household #" + household.householdId());

                    line("Type: " + display(household.type().name()));
                });

        space();

        heading("TRAITS");

        human.getComponent(TraitComponent.class)
                .ifPresentOrElse(traits -> {

                    if (traits.getTraits().isEmpty()) {

                        muted("No special traits.");

                    } else {

                        for (var trait : traits.getTraits()) {

                            line(trait.name());
                        }
                    }

                }, () -> muted("No trait information."));

        space();

        heading("SKILLS");

        human.getComponent(SkillComponent.class)
                .ifPresent(skills -> {

                    for (SkillType skill : SkillType.values()) {

                        double value = skills.getLevel(skill);

                        bar(
                                display(skill.name()),
                                format(1 + value * 0.09) + " / 10",
                                value,
                                GOOD
                        );
                    }
                });

        space();

        heading("PERSONALITY");

        human.getComponent(PersonalityComponent.class)
                .ifPresent(personality -> {

                    for (PersonalityAttribute attribute :
                            PersonalityAttribute.values()) {

                        double value = personality.get(attribute);

                        bar(
                                display(attribute.name()),
                                format(1 + value * 9) + " / 10",
                                value * 100,
                                ACCENT
                        );
                    }
                });
    }

    private void needs(Entity human) {

        heading("PHYSICAL NEEDS");

        human.getComponent(NeedsComponent.class)
                .ifPresent(needs -> {

                    double food = 100 - needs.getHunger();
                    double water = 100 - needs.getThirst();
                    double rest = 100 - needs.getFatigue();

                    bar("Food satisfaction", food, condition(food));

                    bar("Hydration", water, condition(water));

                    bar("Rest", rest, condition(rest));
                });

        human.getComponent(StaminaComponent.class)
                .ifPresent(stamina -> {

                    bar(
                            "Stamina",
                            stamina.getStamina(),
                            condition(stamina.getStamina())
                    );

                    line(
                            "Exhausted: "
                            + (stamina.isExhausted() ? "Yes" : "No")
                    );
                });

        space();

        heading("CURRENT ACTIVITY");

        human.getComponent(ActivityComponent.class)
                .ifPresent(activity -> {

                    line(
                            "Current: "
                            + display(
                                    activity.getCurrentActivity().name()
                            )
                    );

                    line(
                            "Intended: "
                            + display(
                                    activity.getIntendedActivity().name()
                            )
                    );
                });

        human.getComponent(ThreatComponent.class)
                .ifPresent(threat -> {

                    line(
                            "Fleeing: "
                            + (threat.isActivelyFleeing()
                                    ? "Yes" : "No")
                    );

                    line(
                            "Taking refuge: "
                            + (threat.isTakingRefuge()
                                    ? "Yes" : "No")
                    );
                });

        space();

        heading("MOVEMENT");

        human.getComponent(MovementComponent.class)
                .ifPresent(movement -> {

                    line(
                            "Base speed: "
                            + format(movement.getSpeed())
                            + " m/s"
                    );

                    if (movement.hasDestination()) {

                        line(
                                "Destination: "
                                + format(movement.getDestinationX())
                                + ", "
                                + format(movement.getDestinationY())
                        );

                    } else {

                        muted("No movement destination.");
                    }
                });

        human.getComponent(PositionComponent.class)
                .ifPresent(position -> {

                    line(
                            "Position: "
                            + format(position.x())
                            + ", "
                            + format(position.y())
                    );
                });

        space();

        heading("PSYCHOLOGY");

        human.getComponent(PsychologyComponent.class)
                .ifPresentOrElse(psychology -> {

                    bar(
                            "Nerve",
                            format(psychology.getNerve())
                                    + " / 10",
                            psychology.getNerve() * 10,
                            GOOD
                    );

                    bar(
                            "Panic",
                            psychology.getPanic(),
                            psychology.getPanic() >= 70
                                    ? BAD : WARNING
                    );

                    bar(
                            "Stress",
                            psychology.getStress(),
                            WARNING
                    );

                    bar(
                            "Nerve experience",
                            psychology.getNerveExperience(),
                            ACCENT
                    );

                    line(
                            "Survived encounters: "
                            + psychology.getSurvivedEncounters()
                    );

                    space();

                    if (psychology.getPanic() >= 75) {

                        line("Mental state: Panicked");

                    } else if (psychology.getPanic() >= 45) {

                        line("Mental state: Frightened");

                    } else if (psychology.getStress() >= 50) {

                        line("Mental state: Stressed");

                    } else {

                        line("Mental state: Composed");
                    }

                }, () -> muted("No psychology data."));
    }

    private void health(Entity human) {

        heading("PHYSICAL CONDITION");

        human.getComponent(HealthComponent.class)
                .ifPresent(health -> {

                    bar(
                            "Human health",
                            health.getHealth(),
                            condition(health.getHealth())
                    );

                    String status = human.getComponent(EvacuatedComponent.class)
                            .map(record -> "Evacuated via " + record.exitName())
                            .orElse(health.isAlive() ? "Alive" : "Deceased");
                    line("Status: " + status);

                    line(
                            "Infected: "
                            + (health.isInfected()
                                    ? "Yes" : "No")
                    );
                });

        space();

        heading("WOUNDS");

        var wounds = human.getComponent(HealthComponent.class)
                .map(HealthComponent::getWounds).orElse(List.of());

        if (wounds.isEmpty()) {
            muted("No wounds recorded.");
        } else {
            for (var wound : wounds.reversed()) {
                line(display(wound.type().name()) + " | " + format(wound.damage())
                        + " damage | " + time(wound.time())
                        + (wound.isTreated() ? " | Bandaged" : " | Unbandaged")
                        + switch (wound.status()) {
                            case OPEN -> "";
                            case DISINFECTED -> " | Disinfected";
                            case COMPLICATION -> " | Complication";
                            case RECOVERED -> " | Complication treated";
                        });
            }
        }

        space();

        heading("INFECTION - OBSERVER DATA");

        human.getComponent(InfectionComponent.class)
                .ifPresentOrElse(infection -> {

                    line(
                            "Infected at: "
                            + time(infection.infectionTime())
                    );

                    line(
                            "Symptoms at: "
                            + time(infection.symptomTime())
                    );

                    line(
                            "Terminal stage at: "
                            + time(infection.terminalTime())
                    );

                    infection.getSourceId().ifPresent(source -> {

                        line("Source: Agent #" + source);
                    });

                }, () -> muted("No infection recorded."));

        space();

        heading("COMBAT RECORD");

        human.getComponent(CombatComponent.class)
                .ifPresent(combat -> {

                    line("Attacks: " + combat.getAttacks());

                    line("Kills: " + combat.getKills());

                    line(
                            "Fighting: "
                            + (combat.isFighting()
                                    ? "Yes" : "No")
                    );
                });

        space();

        heading("REANIMATION");

        human.getComponent(ZombieComponent.class)
                .ifPresentOrElse(zombie -> {

                    line(
                            "State: "
                            + display(zombie.getState().name())
                    );

                    human.getComponent(ZombieVariantComponent.class)
                            .ifPresent(variant -> {

                                line(
                                        "Variant: "
                                        + variant.variant().name()
                                );
                            });

                    human.getComponent(ZombieHealthComponent.class)
                            .ifPresent(health -> {

                                double percentage =
                                        health.getHealth()
                                        / health.getMaximumHealth()
                                        * 100;

                                bar(
                                        "Zombie integrity",
                                        format(health.getHealth())
                                            + " / "
                                            + format(
                                                health.getMaximumHealth()
                                            ),
                                        percentage,
                                        BAD
                                );
                            });

                }, () -> muted("Not reanimated."));

        human.getComponent(DeathComponent.class)
                .ifPresent(death -> {

                    space();

                    heading("DEATH RECORD");

                    line("Time: " + time(death.simulationTime()));

                    line("Cause: " + death.cause());
                });
    }

    private String time(long seconds) {

        long day = seconds / 86400 + 1;

        long hour = seconds / 3600 % 24;

        long minute = seconds / 60 % 60;

        return String.format(
                Locale.ROOT,
                "Day %d, %02d:%02d",
                day, hour, minute
        );
    }

    private void social(Entity human, WorldState world) {

        heading("HOUSEHOLD");

        human.getComponent(HouseholdComponent.class)
                .ifPresent(household -> {

                    line("Household #" + household.householdId());

                    line(display(household.type().name()));
                });

        space();

        human.getComponent(FactionComponent.class).ifPresent(faction -> {
            heading("SHELTER GROUP");
            line("Group #" + faction.getId() + " | Building #" + faction.getShelterId());
            line("Leader: Agent #" + faction.getLeaderId());
            if (faction.getSupplyRunnerId() >= 0) {
                line("Supply runner: Agent #" + faction.getSupplyRunnerId());
            }
            line("Members: " + faction.getActiveMemberCount()
                    + " | Confirmed losses: " + (faction.getMemberCount() - faction.getActiveMemberCount()));
            line("Admission: " + switch (faction.getAdmissionRule()) {
                case MUTUAL_TRUST -> "Mutual trust";
                case CLOSE_TIES -> "Close ties only";
                case SKILLS_OR_SUPPLIES -> "Trust plus skills or supplies";
            });
            if (faction.hasQuietPerimeter()) {
                line("Quiet perimeter: walk, speak softly, fire only at close threats");
            }
            if (!faction.getAllies().isEmpty()) {
                line("Allied groups: " + faction.getAllies().stream().map(id -> "#" + id)
                        .collect(java.util.stream.Collectors.joining(", ")));
            }
            line("Formed: " + time(faction.getFormedAt()));
            space();
        });

        heading("RELATIONSHIPS");

        human.getComponent(RelationshipComponent.class)
                .ifPresentOrElse(relationships -> {

                    if (relationships.size() == 0) {

                        muted("No recorded relationships.");

                        return;
                    }

                    for (var relationship :
                            relationships.getRelationships()) {

                        long id = relationship.getTargetId();

                        String name = world.getRecordedEntity(id)
                                .flatMap(entity ->
                                        entity.getComponent(
                                                HumanComponent.class
                                        ))
                                .map(HumanComponent::getFullName)
                                .orElse("Agent #" + id);

                        line(name + " (#" + id + ")");

                        muted(
                                display(
                                        relationship.getType().name()
                                )
                        );

                        double individualTrust =
                                com.zsim.core.social.TrustModel
                                    .getTrust(human, id);

                        bar(
                                "Trust",
                                format(individualTrust) + " / 10",
                                individualTrust * 10,
                                individualTrust >= 7 ? GOOD
                                    : individualTrust >= 4
                                        ? WARNING : BAD
                        );

                        double affinity =
                                relationship.getAffinity();

                        bar(
                                "Affinity",
                                format(affinity * 10) + " / 10",
                                affinity * 100,
                                GOOD
                        );

                        space();
                    }

                }, () -> muted("No social information."));

        heading("INTERPERSONAL TRUST");

        human.getComponent(TrustComponent.class)
                .ifPresentOrElse(trust -> {

                    line(
                            "Known individuals: "
                            + trust.getRecords().size()
                    );

                    space();

                    var records = new java.util.ArrayList<>(
                            trust.getRecords().values()
                    );

                    records.sort(
                            java.util.Comparator
                                    .comparingDouble(
                                        TrustComponent.TrustRecord::getTrust
                                    )
                                    .reversed()
                                    .thenComparingLong(
                                        TrustComponent.TrustRecord::getTargetId
                                    )
                    );

                    for (var record : records) {

                        String name = world
                                .getRecordedEntity(record.getTargetId())
                                .flatMap(entity ->
                                        entity.getComponent(
                                                HumanComponent.class
                                        ))
                                .map(HumanComponent::getFullName)
                                .orElse(
                                        "Agent #"
                                        + record.getTargetId()
                                );

                        line(name);

                        double value = record.getTrust();

                        bar(
                                "Trust",
                                format(value) + " / 10",
                                value * 10,
                                value >= 7 ? GOOD
                                    : value >= 4 ? WARNING
                                    : BAD
                        );

                        double difference =
                                value - record.getInitialTrust();

                        muted(
                                String.format(
                                        Locale.ROOT,
                                        "Initial: %.1f | Change: %+.2f",
                                        record.getInitialTrust(),
                                        difference
                                )
                        );

                        muted(
                                "Positive interactions: "
                                + record.getPositiveInteractions()
                        );

                        muted(
                                "Negative interactions: "
                                + record.getNegativeInteractions()
                        );

                        if (record.getLastInteraction() >= 0) {

                            muted(
                                    "Last interaction: "
                                    + time(record.getLastInteraction())
                            );
                        }

                        space();
                    }

                    heading("RECENT TRUST EVENTS");

                    int displayed = 0;

                    for (var event : trust.getHistory()) {

                        if (displayed++ >= 30) {
                            break;
                        }

                        String name = world
                                .getRecordedEntity(event.targetId())
                                .flatMap(entity ->
                                        entity.getComponent(
                                                HumanComponent.class
                                        ))
                                .map(HumanComponent::getFullName)
                                .orElse(
                                        "Agent #" + event.targetId()
                                );

                        muted(time(event.time()));

                        line(name);

                        line(display(event.type().name()));

                        line(
                                String.format(
                                        Locale.ROOT,
                                        "Trust: %.2f -> %.2f",
                                        event.previousTrust(),
                                        event.newTrust()
                                )
                        );

                        detail(event.reason());

                        space();
                    }

                }, () -> muted("No individual trust records."));
    }

    private void gear(Entity human) {

        heading("EQUIPPED ITEMS");

        human.getComponent(EquipmentComponent.class)
                .ifPresentOrElse(equipment -> {

                    line(
                            "Weapon: "
                            + display(
                                    equipment.getWeapon().name()
                            )
                    );

                }, () -> muted("No equipment recorded."));

        space();

        heading("PERSONAL INVENTORY");

        human.getComponent(InventoryComponent.class)
                .ifPresentOrElse(inventory -> {

                    line(String.format(Locale.ROOT, "Carried load   %.1f / %.1f kg",
                            CarryingCapacity.carriedGrams(human, inventory) / 1000.0,
                            CarryingCapacity.maximumGrams(human) / 1000.0));

                    boolean empty = true;

                    for (ResourceType resource :
                            ResourceType.values()) {

                        int amount = inventory.getAmount(resource);

                        if (amount <= 0) {
                            continue;
                        }

                        empty = false;

                        line(
                                display(resource.name())
                                + ": " + amount
                        );
                    }

                    if (empty) {

                        muted("Inventory is empty.");
                    }

                }, () -> muted("No inventory component."));

        space();

        heading("PENDING SUPPLY DELIVERY");

        human.getComponent(SupplyDeliveryComponent.class)
                .ifPresentOrElse(delivery -> {

                    if (!delivery.hasDelivery()) {

                        muted("No pending delivery.");

                        return;
                    }

                    line(
                            "Destination: Building #"
                            + delivery.getDestinationId()
                    );

                    for (var entry :
                            delivery.getPending().entrySet()) {

                        line(
                                display(entry.getKey().name())
                                + ": " + entry.getValue()
                        );
                    }

                }, () -> muted("No pending delivery."));

        space();

        heading("CARRYING CAPACITY");

        muted("Weight-based capacity not installed.");
    }

    private void home(Entity human, WorldState world) {

        heading("RESIDENCE");

        human.getComponent(ResidenceComponent.class)
                .ifPresentOrElse(residence -> {

                    line(
                            "Original: #"
                            + residence.getOriginalBuildingId()
                    );

                    residence.getCurrentBuildingId()
                            .ifPresentOrElse(id -> {

                                line(
                                        "Current: "
                                        + buildingName(world, id)
                                );

                            }, () -> line("Currently homeless"));

                    residence.getTemporaryShelterId()
                            .ifPresent(id -> {

                                line(
                                        "Temporary: "
                                        + buildingName(world, id)
                                );
                            });

                }, () -> muted("No residence recorded."));

        Entity shelter = SupplyAssessment.shelter(
                world, human
        );

        space();

        heading("HOUSEHOLD SUPPLIES");

        var supplies = SupplyAssessment.assess(
                world, human
        );

        line("Assessed occupants: " + supplies.occupants());

        line(
                "Desired reserve: "
                + format(supplies.desiredDays())
                + " days"
        );

        bar(
                "Food reserve",
                format(supplies.foodDays()) + " days",
                supplies.foodDays()
                        / supplies.desiredDays() * 100,
                WARNING
        );

        bar(
                "Water reserve",
                format(supplies.waterDays()) + " days",
                supplies.waterDays()
                        / supplies.desiredDays() * 100,
                ACCENT
        );

        line("Food deficit: " + supplies.foodDeficit());

        line("Water deficit: " + supplies.waterDeficit());

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        boolean atHome =
                shelter != null
                && position != null
                && SupplyAssessment.inside(position, shelter);

        muted(atHome
                ? "Based on observed shelter supplies."
                : "Away: personal supplies only.");

        if (shelter == null) {

            space();

            muted("No preferred shelter.");

            return;
        }

        space();

        heading("SHELTER DEFENSES - OBSERVER DATA");

        shelter.getComponent(FortificationComponent.class)
                .ifPresent(defense -> {

                    line(
                            "Level: "
                            + display(defense.getLevel().name())
                    );

                    double maximum =
                            defense.getMaximumDurability();

                    double durability =
                            maximum <= 0
                            ? 0
                            : defense.getDurability()
                                / maximum * 100;

                    bar(
                            "Barricade condition",
                            durability,
                            condition(durability)
                    );
                });

        space();

        shelter.getComponent(FarmComponent.class).ifPresent(farm -> {
            heading("CROP");
            if (farm.hasCrop()) {
                line("Expected harvest: " + time(farm.getReadyAt()));
                line("Projected food: " + farm.getProjectedFood());
            } else {
                muted("No crop planted.");
            }
            space();
        });

        heading("SHELTER INVENTORY - OBSERVER DATA");

        shelter.getComponent(InventoryComponent.class)
                .ifPresent(inventory -> {

                    for (ResourceType resource :
                            ResourceType.values()) {

                        int amount =
                                inventory.getAmount(resource);

                        if (amount > 0) {

                            line(
                                    display(resource.name())
                                    + ": " + amount
                            );
                        }
                    }
                });
    }

    private void knowledge(Entity human, WorldState world) {

        heading("OUTBREAK AWARENESS");

        human.getComponent(OutbreakAwarenessComponent.class)
                .ifPresentOrElse(awareness -> {

                    line("Aware since: " + time(
                            awareness.awarenessTime()
                    ));

                    detail(awareness.reason());

                }, () -> muted("Not outbreak-aware."));

        space();

        heading("COMMUNICATION");

        human.getComponent(CommunicationComponent.class)
                .ifPresentOrElse(communication -> {

                    bar(
                            "Warning confidence",
                            communication.getConfidence() * 100,
                            ACCENT
                    );

                    line(
                            "Independent sources: "
                            + communication.getReports().size()
                    );

                    line(
                            "Warnings received: "
                            + communication.getWarningsReceived()
                    );

                    line(
                            "Warnings sent: "
                            + communication.getWarningsSent()
                    );

                    for (var report :
                            communication.getReports()) {

                        space();

                        line(
                                "Source: Agent #"
                                + report.originalSourceId()
                        );

                        muted(time(report.observedTime()));

                        bar(
                                "Credibility",
                                report.credibility() * 100,
                                ACCENT
                        );

                        line("Relays: " + report.relayCount());

                        if (report.hasLocation()) {

                            line(
                                    "Danger: "
                                    + format(report.dangerX())
                                    + ", "
                                    + format(report.dangerY())
                            );
                        }
                    }

                }, () -> muted("No warnings received."));

        space();

        heading("KNOWN DANGER LOCATIONS");

        human.getComponent(ThreatComponent.class)
                .ifPresent(threat -> {

                    for (var memory : threat.getMemories()) {

                        line(
                                "Location: "
                                + format(memory.x())
                                + ", "
                                + format(memory.y())
                        );

                        muted(time(memory.observedTime()));
                    }
                });

        space();

        heading("KNOWN BUILDINGS");

        human.getComponent(BuildingKnowledgeComponent.class)
                .ifPresentOrElse(knowledge -> {

                    line(
                            "Known locations: "
                            + knowledge.getKnownBuildings().size()
                    );

                    for (long id : knowledge.getKnownBuildings()) {

                        line(buildingName(world, id));
                    }

                }, () -> muted("No recorded locations."));

        space();

        heading("NAVIGATION MEMORY");

        human.getComponent(RouteMemoryComponent.class)
                .ifPresent(memory -> {

                    line(
                            "Known obstacles: "
                            + memory.getKnownObstacleCount()
                    );
                });
    }

    private void log(Entity human) {

        heading("PERSONAL CHRONICLE");

        human.getComponent(PersonalHistoryComponent.class)
                .ifPresentOrElse(history -> {

                    line(
                            "Recorded events: "
                            + history.getTotalEvents()
                    );

                    space();

                    for (var event : history.getEvents()) {

                        muted(
                                time(event.time())
                                + " | "
                                + display(
                                        event.category().name()
                                )
                        );

                        Color color = switch (
                                event.importance()) {

                            case CRITICAL -> BAD;
                            case IMPORTANT -> WARNING;
                            case NORMAL -> PRIMARY;
                            case MINOR -> SECONDARY;
                        };

                        rows.add(
                                new Row(
                                        display(
                                                event.importance()
                                                        .name()
                                        ),
                                        color,
                                        null,
                                        null
                                )
                        );

                        detail(event.description());

                        space();
                    }

                }, () -> muted("No recorded personal events."));

        space();


        heading("SCAVENGING HISTORY");

        human.getComponent(SupplyDeliveryComponent.class)
                .ifPresentOrElse(delivery -> {

                    line(
                            "Successful collections: "
                            + delivery.getCompletedTrips()
                    );

                    line(
                            "Completed deliveries: "
                            + delivery.getCompletedDeliveries()
                    );

                    space();

                    heading("TOTAL COLLECTED");

                    for (var entry :
                            delivery.getCollected().entrySet()) {

                        line(
                                display(entry.getKey().name())
                                + ": " + entry.getValue()
                        );
                    }

                    space();

                    heading("TOTAL DELIVERED");

                    for (var entry :
                            delivery.getDelivered().entrySet()) {

                        line(
                                display(entry.getKey().name())
                                + ": " + entry.getValue()
                        );
                    }

                }, () -> muted("No supply collections recorded."));

        space();

        heading("RECENT DECISIONS");

        human.getComponent(DecisionComponent.class)
                .ifPresentOrElse(decision -> {

                    if (decision.getHistory().isEmpty()) {

                        muted("No recorded decision changes.");
                    }

                    for (var event : decision.getHistory()) {

                        muted(time(event.time()));

                        line(
                                display(event.previous().name())
                                + " -> "
                                + display(event.selected().name())
                        );

                        line(
                                "Utility: "
                                + format(event.utility())
                        );

                        detail(event.reason());

                        space();
                    }

                }, () -> muted("No utility decisions recorded."));

        space();

        heading("RESIDENCE HISTORY");

        human.getComponent(ResidenceComponent.class)
                .ifPresent(residence -> {

                    for (var event : residence.getHistory()) {

                        muted(time(event.simulationTime()));

                        line(
                                "#" + event.previousBuildingId()
                                + " -> #"
                                + event.newBuildingId()
                        );

                        detail(event.reason());

                        space();
                    }
                });
    }

    private void ai(Entity human) {

        heading("CURRENT BEHAVIOR");

        line("Executing: " + currentActivity(human));

        human.getComponent(ScavengingComponent.class)
                .ifPresent(scavenging -> {

                    if (scavenging.isActive()) {

                        line(
                                "Scavenge: "
                                + display(
                                        scavenging.getResource().name()
                                )
                        );

                        line(
                                "Target building: #"
                                + scavenging.getTargetBuildingId()
                        );
                    }
                });

        human.getComponent(SupplyDeliveryComponent.class)
                .ifPresent(delivery -> {

                    if (delivery.hasDelivery()) {

                        line(
                                "Deliver to: #"
                                + delivery.getDestinationId()
                        );
                    }
                });

        space();

        heading("UTILITY DECISION");

        human.getComponent(DecisionComponent.class)
                .ifPresentOrElse(decision -> {

                    bar(
                            display(
                                    decision.getSelectedAction()
                                            .name()
                            ),
                            format(decision.getSelectedUtility())
                                + " / 100",
                            decision.getSelectedUtility(),
                            GOOD
                    );

                    detail(decision.getReason());

                    line(
                            "Selected at: "
                            + time(decision.getSelectedAt())
                    );

                    line(
                            "Commitment until: "
                            + time(decision.getCommittedUntil())
                    );

                    space();

                    heading("AVAILABLE ACTIONS");

                    for (var evaluation :
                            decision.getEvaluations()) {

                        if (!evaluation.available()) {

                            continue;
                        }

                        boolean selected =
                                evaluation.action()
                                == decision.getSelectedAction();

                        bar(
                                (selected ? "> " : "")
                                + display(
                                        evaluation.action().name()
                                ),
                                format(evaluation.utility())
                                    + " / 100",
                                evaluation.utility(),
                                selected ? GOOD : ACCENT
                        );

                        detail(evaluation.reason());
                    }

                    space();

                    heading("UNAVAILABLE ACTIONS");

                    for (var evaluation :
                            decision.getEvaluations()) {

                        if (evaluation.available()) {

                            continue;
                        }

                        muted(display(evaluation.action().name()));

                        detail(evaluation.reason());
                    }

                }, () -> {

                    muted("No utility decision recorded.");

                    muted("Ordinary civilians use daily routines.");
                });
    }

    private void detail(String text) {

        if (text == null || text.isBlank()) {

            return;
        }

        // Break longer explanations into readable rows.

        int maxCharacters = Math.max(
                20,
                (int) ((panelWidth - 24) / 8)
        );

        String remaining = text.trim();

        while (remaining.length() > maxCharacters) {

            int split = remaining.lastIndexOf(
                    ' ',
                    maxCharacters
            );

            if (split <= 0) {

                split = maxCharacters;
            }

            muted(remaining.substring(0, split));

            remaining = remaining.substring(split).trim();
        }

        if (!remaining.isEmpty()) {

            muted(remaining);
        }
    }

    public void dispose() {

        batch.dispose();
        font.dispose();
        shapes.dispose();
    }
}
