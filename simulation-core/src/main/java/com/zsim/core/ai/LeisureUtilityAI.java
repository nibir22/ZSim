package com.zsim.core.ai;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.skills.SkillType;
import com.zsim.core.world.terrain.TileMap;

import java.util.Random;

public final class LeisureUtilityAI {

    public double calculateRestUtility(Entity human) {

        NeedsComponent needs = human
                .getComponent(NeedsComponent.class)
                .orElseThrow();

        double fatigue = needs.getFatigue() / 100.0;
        double hunger = needs.getHunger() / 100.0;
        double thirst = needs.getThirst() / 100.0;

        double cautiousness = personality(
                human,
                PersonalityAttribute.CAUTIOUSNESS
        );

        double sociability = personality(
                human,
                PersonalityAttribute.SOCIABILITY
        );

        return clamp(
                0.20
                + fatigue * 0.45
                + hunger * 0.20
                + thirst * 0.25
                + cautiousness * 0.15
                + (1.0 - sociability) * 0.10
        );
    }

    public double calculateExploreUtility(Entity human) {

        NeedsComponent needs = human
                .getComponent(NeedsComponent.class)
                .orElseThrow();

        double curiosity = personality(
                human,
                PersonalityAttribute.CURIOSITY
        );

        double sociability = personality(
                human,
                PersonalityAttribute.SOCIABILITY
        );

        double fitness = human
                .getComponent(SkillComponent.class)
                .map(skills ->
                        skills.getLevel(SkillType.FITNESS))
                .orElse(0.0) / 100.0;

        double fatigue = needs.getFatigue() / 100.0;
        double hunger = needs.getHunger() / 100.0;
        double thirst = needs.getThirst() / 100.0;

        return clamp(
                0.20
                + curiosity * 0.35
                + sociability * 0.20
                + fitness * 0.15
                - fatigue * 0.30
                - hunger * 0.15
                - thirst * 0.20
        );
    }

    public boolean shouldInterruptExploration(
            Entity human
    ) {

        NeedsComponent needs = human
                .getComponent(NeedsComponent.class)
                .orElseThrow();

        return needs.getFatigue() >= 80
                || needs.getHunger() >= 80
                || needs.getThirst() >= 80;
    }

    public void decide(
            Entity human,
            LeisureComponent leisure,
            PositionComponent home,
            TileMap map,
            long simulationTime
    ) {

        Random random = human
                .getComponent(MovementComponent.class)
                .orElseThrow()
                .getRandom();

        double restUtility =
                calculateRestUtility(human);

        double exploreUtility =
                calculateExploreUtility(human);

        // A small random variation prevents completely
        // identical behavior between similar individuals.
        restUtility += random.nextDouble() * 0.15;
        exploreUtility += random.nextDouble() * 0.15;

        if (shouldInterruptExploration(human)
                || restUtility >= exploreUtility) {

            chooseRest(leisure, random, simulationTime);

            return;
        }

        // Explore a location near the current home.
        for (int attempt = 0; attempt < 12; attempt++) {

            double angle =
                    random.nextDouble() * Math.PI * 2;

            double distance =
                    40 + random.nextDouble() * 160;

            double x = home.x()
                    + Math.cos(angle) * distance;

            double y = home.y()
                    + Math.sin(angle) * distance;

            int tileX = (int) Math.floor(
                    x / map.getTileSize()
            );

            int tileY = (int) Math.floor(
                    y / map.getTileSize()
            );

            if (!map.isInside(tileX, tileY)) {
                continue;
            }

            if (!map.getTerrain(tileX, tileY).isWalkable()) {
                continue;
            }

            long duration =
                    (15 + random.nextInt(46)) * 60L;

            leisure.explore(
                    x,
                    y,
                    simulationTime + duration
            );

            return;
        }

        chooseRest(leisure, random, simulationTime);
    }

    private void chooseRest(
            LeisureComponent leisure,
            Random random,
            long simulationTime
    ) {

        long duration =
                (30 + random.nextInt(91)) * 60L;

        leisure.restAtHome(
                simulationTime + duration
        );
    }

    private double personality(
            Entity human,
            PersonalityAttribute attribute
    ) {

        return human
                .getComponent(PersonalityComponent.class)
                .map(personality ->
                        personality.get(attribute))
                .orElse(0.5);
    }

    private double clamp(double value) {

        return Math.max(0, Math.min(1, value));
    }
}
