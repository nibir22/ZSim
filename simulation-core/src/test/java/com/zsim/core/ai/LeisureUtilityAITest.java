package com.zsim.core.ai;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LeisureUtilityAITest {

    private final LeisureUtilityAI ai =
            new LeisureUtilityAI();

    private Entity human;

    @BeforeEach
    void setup() {

        human = new Entity(1);

        human.addComponent(
                new HumanComponent(
                        "James", "Miller", 35
                )
        );

        human.addComponent(
                new NeedsComponent(0, 0, 0)
        );

        human.addComponent(
                new PersonalityComponent()
        );

        human.addComponent(
                new SkillComponent()
        );

        human.addComponent(
                new MovementComponent(
                        1.3, 12345L
                )
        );
    }

    @Test
    void curiosityIncreasesExplorationUtility() {

        personality().set(
                PersonalityAttribute.CURIOSITY,
                0.1
        );

        double low =
                ai.calculateExploreUtility(human);

        personality().set(
                PersonalityAttribute.CURIOSITY,
                0.9
        );

        double high =
                ai.calculateExploreUtility(human);

        assertTrue(high > low);
    }

    @Test
    void fatigueIncreasesRestUtility() {

        double rested =
                ai.calculateRestUtility(human);

        human.addComponent(
                new NeedsComponent(0, 0, 90)
        );

        double exhausted =
                ai.calculateRestUtility(human);

        assertTrue(exhausted > rested);
    }

    @Test
    void thirstReducesExplorationUtility() {

        double hydrated =
                ai.calculateExploreUtility(human);

        human.addComponent(
                new NeedsComponent(0, 90, 0)
        );

        double thirsty =
                ai.calculateExploreUtility(human);

        assertTrue(hydrated > thirsty);
    }

    @Test
    void exhaustedAgentInterruptsExploration() {

        human.addComponent(
                new NeedsComponent(0, 0, 95)
        );

        assertTrue(
                ai.shouldInterruptExploration(human)
        );
    }

    @Test
    void satisfiedAgentDoesNotInterruptExploration() {

        assertFalse(
                ai.shouldInterruptExploration(human)
        );
    }

    @Test
    void criticalNeedsForceRestDecision() {

        human.addComponent(
                new NeedsComponent(0, 95, 0)
        );

        LeisureComponent leisure =
                new LeisureComponent();

        ai.decide(
                human,
                leisure,
                new PositionComponent(500, 500),
                new TileMap(100, 100, 10),
                1000
        );

        assertEquals(
                LeisureComponent.Choice.REST_AT_HOME,
                leisure.getChoice()
        );

        assertTrue(
                leisure.getNextDecisionTime() > 1000
        );
    }

    @Test
    void curiousRestedAgentChoosesExploration() {

        personality().set(
                PersonalityAttribute.CURIOSITY,
                1.0
        );

        personality().set(
                PersonalityAttribute.SOCIABILITY,
                1.0
        );

        personality().set(
                PersonalityAttribute.CAUTIOUSNESS,
                0.0
        );

        LeisureComponent leisure =
                new LeisureComponent();

        ai.decide(
                human,
                leisure,
                new PositionComponent(500, 500),
                new TileMap(100, 100, 10),
                1000
        );

        assertEquals(
                LeisureComponent.Choice.EXPLORE,
                leisure.getChoice()
        );

        double distance = Math.hypot(
                leisure.getTargetX() - 500,
                leisure.getTargetY() - 500
        );

        assertTrue(distance >= 39.99);
        assertTrue(distance <= 200.01);

        assertTrue(
                leisure.getNextDecisionTime() > 1000
        );
    }

    private PersonalityComponent personality() {

        return human.getComponent(
                PersonalityComponent.class
        ).orElseThrow();
    }
}
