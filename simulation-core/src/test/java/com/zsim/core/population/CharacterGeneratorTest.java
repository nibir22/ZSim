package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.skills.SkillType;
import com.zsim.core.traits.*;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CharacterGeneratorTest {

    private final TraitDefinition brave =
            new TraitDefinition(
                    "brave",
                    "Brave",
                    "Reduced fear.",
                    1.0,
                    12,
                    Set.of("cowardly"),
                    Map.of(
                            TraitModifier.FEAR_RESPONSE,
                            0.75
                    )
            );

    private final TraitDefinition cowardly =
            new TraitDefinition(
                    "cowardly",
                    "Cowardly",
                    "Increased fear.",
                    1.0,
                    12,
                    Set.of("brave"),
                    Map.of(
                            TraitModifier.FEAR_RESPONSE,
                            1.35
                    )
            );

    private final TraitCatalog catalog =
            new TraitCatalog(List.of(brave, cowardly));

    private WorldState createWorld(long seed, int age) {

        WorldState world = new WorldState(
                "Test World",
                seed,
                new TileMap(10, 10, 10)
        );

        Entity human = new Entity(1);

        human.addComponent(new HumanComponent(
                "James", "Miller", age
        ));

        world.addEntity(human);

        return world;
    }

    private Entity generateHuman(long seed, int age) {

        WorldState world = createWorld(seed, age);

        new CharacterGenerator(catalog).generate(world);

        return world.getEntity(1).orElseThrow();
    }

    @Test
    void incompatibleTraitsCannotCoexist() {

        TraitComponent traits = new TraitComponent();

        assertTrue(traits.add(brave));
        assertFalse(traits.add(cowardly));

        assertEquals(1, traits.size());
    }

    @Test
    void duplicateTraitsAreRejected() {

        TraitComponent traits = new TraitComponent();

        assertTrue(traits.add(brave));
        assertFalse(traits.add(brave));
    }

    @Test
    void traitModifiersAreApplied() {

        TraitComponent traits = new TraitComponent();

        assertEquals(
                1.0,
                traits.getModifier(
                        TraitModifier.FEAR_RESPONSE
                )
        );

        traits.add(brave);

        assertEquals(
                0.75,
                traits.getModifier(
                        TraitModifier.FEAR_RESPONSE
                )
        );
    }

    @Test
    void generatesAllCharacterComponents() {

        Entity human = generateHuman(12345, 30);

        assertTrue(human.hasComponent(
                PersonalityComponent.class
        ));

        assertTrue(human.hasComponent(
                TraitComponent.class
        ));

        assertTrue(human.hasComponent(
                SkillComponent.class
        ));
    }

    @Test
    void personalityValuesAreWithinRange() {

        Entity human = generateHuman(12345, 30);

        PersonalityComponent personality = human
                .getComponent(PersonalityComponent.class)
                .orElseThrow();

        for (PersonalityAttribute attribute :
                PersonalityAttribute.values()) {

            double value = personality.get(attribute);

            assertTrue(value >= 0 && value <= 1);
        }
    }

    @Test
    void minimumTraitAgeIsRespected() {

        Entity human = generateHuman(12345, 5);

        TraitComponent traits = human
                .getComponent(TraitComponent.class)
                .orElseThrow();

        assertEquals(0, traits.size());
    }

    @Test
    void sameSeedProducesSameCharacter() {

        Entity first = generateHuman(12345, 30);
        Entity second = generateHuman(12345, 30);

        assertEquals(
                first.getComponent(PersonalityComponent.class)
                        .orElseThrow().getAttributes(),

                second.getComponent(PersonalityComponent.class)
                        .orElseThrow().getAttributes()
        );

        assertEquals(
                List.copyOf(
                        first.getComponent(TraitComponent.class)
                                .orElseThrow().getTraits()
                ),

                List.copyOf(
                        second.getComponent(TraitComponent.class)
                                .orElseThrow().getTraits()
                )
        );

        assertEquals(
                first.getComponent(SkillComponent.class)
                        .orElseThrow().getSkills(),

                second.getComponent(SkillComponent.class)
                        .orElseThrow().getSkills()
        );
    }

    @Test
    void skillsCannotExceedMaximum() {

        SkillComponent skills = new SkillComponent();

        skills.setLevel(SkillType.MEDICINE, 95);

        skills.improve(SkillType.MEDICINE, 20);

        assertEquals(
                100,
                skills.getLevel(SkillType.MEDICINE)
        );
    }

    @Test
    void personalityChangesAreClamped() {

        PersonalityComponent personality =
                new PersonalityComponent();

        personality.modify(
                PersonalityAttribute.TRUST, -2
        );

        assertEquals(
                0,
                personality.get(PersonalityAttribute.TRUST)
        );
    }

    @Test
    void generationDoesNotOverwriteExistingExperience() {

        WorldState world = createWorld(12345, 30);

        CharacterGenerator generator =
                new CharacterGenerator(catalog);

        generator.generate(world);

        Entity human = world.getEntity(1).orElseThrow();

        SkillComponent skills = human
                .getComponent(SkillComponent.class)
                .orElseThrow();

        skills.setLevel(SkillType.MEDICINE, 85);

        generator.generate(world);

        assertEquals(
                85,
                human.getComponent(SkillComponent.class)
                        .orElseThrow()
                        .getLevel(SkillType.MEDICINE)
        );
    }
}
