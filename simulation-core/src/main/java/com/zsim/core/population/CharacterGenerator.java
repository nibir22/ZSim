package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.skills.SkillType;
import com.zsim.core.traits.TraitCatalog;
import com.zsim.core.traits.TraitDefinition;
import com.zsim.core.world.WorldState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

public final class CharacterGenerator {

    private static final int MAX_TRAITS = 6;

    private final TraitCatalog traitCatalog;

    public CharacterGenerator(TraitCatalog traitCatalog) {
        this.traitCatalog = Objects.requireNonNull(traitCatalog);
    }

    public void generate(WorldState world) {

        SeedManager seeds = new SeedManager(world.getSeed());

        for (Entity entity : world.getEntities()) {

            HumanComponent human = entity
                    .getComponent(HumanComponent.class)
                    .orElse(null);

            if (human == null) {
                continue;
            }

            generateCharacter(entity, human, seeds);
        }
    }

    private void generateCharacter(
            Entity entity,
            HumanComponent human,
            SeedManager seeds
    ) {

        long id = entity.getId();

        if (!entity.hasComponent(PersonalityComponent.class)) {

            entity.addComponent(generatePersonality(
                    seeds.createRandom(
                            "personality/" + id
                    )
            ));
        }

        PersonalityComponent personality = entity
                .getComponent(PersonalityComponent.class)
                .orElseThrow();

        if (!entity.hasComponent(TraitComponent.class)) {

            entity.addComponent(generateTraits(
                    human.age(),
                    personality,
                    seeds.createRandom(
                            "traits/" + id
                    )
            ));
        }

        if (!entity.hasComponent(SkillComponent.class)) {

            entity.addComponent(generateSkills(
                    human.age(),
                    seeds.createRandom(
                            "skills/" + id
                    )
            ));
        }
    }

    private PersonalityComponent generatePersonality(
            Random random
    ) {

        PersonalityComponent personality =
                new PersonalityComponent();

        for (PersonalityAttribute attribute :
                PersonalityAttribute.values()) {

            double value =
                    0.5 + random.nextGaussian() * 0.18;

            personality.set(
                    attribute,
                    Math.max(0, Math.min(1, value))
            );
        }

        return personality;
    }

    private TraitComponent generateTraits(
            int age,
            PersonalityComponent personality,
            Random random
    ) {

        TraitComponent component = new TraitComponent();

        List<TraitDefinition> candidates =
                new ArrayList<>(traitCatalog.getAll());

        // Shuffle to avoid favoring traits listed first.
        Collections.shuffle(candidates, random);

        for (TraitDefinition trait : candidates) {

            if (component.size() >= MAX_TRAITS) {
                break;
            }

            if (age < trait.minimumAge()
                    || !component.canAdd(trait)) {
                continue;
            }

            double probability = trait.probability()
                    * personalityFactor(trait, personality);

            probability = Math.max(
                    0, Math.min(1, probability)
            );

            if (random.nextDouble() < probability) {
                component.add(trait);
            }
        }

        return component;
    }

    private double personalityFactor(
            TraitDefinition trait,
            PersonalityComponent personality
    ) {

        return switch (trait.id()) {

            case "brave" -> factor(personality.get(
                    PersonalityAttribute.COURAGE
            ));

            case "cowardly" -> factor(1 - personality.get(
                    PersonalityAttribute.COURAGE
            ));

            case "loner" -> factor(1 - personality.get(
                    PersonalityAttribute.SOCIABILITY
            ));

            case "short_tempered" -> factor(personality.get(
                    PersonalityAttribute.AGGRESSION
            ));

            case "family_oriented" -> factor(personality.get(
                    PersonalityAttribute.LOYALTY
            ));

            case "prepared" -> factor(personality.get(
                    PersonalityAttribute.DISCIPLINE
            ));

            default -> 1.0;
        };
    }

    private double factor(double attribute) {
        return 0.25 + 1.5 * attribute;
    }

    private SkillComponent generateSkills(
            int age,
            Random random
    ) {

        SkillComponent skills = new SkillComponent();

        double experienceFactor =
                Math.min(1.0, age / 30.0);

        for (SkillType skill : SkillType.values()) {

            double level;

            switch (skill) {

                case COOKING, FITNESS, NAVIGATION,
                     NEGOTIATION ->

                        level = random.nextDouble()
                                * 25 * experienceFactor;

                default ->

                        level = random.nextDouble()
                                * 10 * experienceFactor;
            }

            skills.setLevel(skill, level);
        }

        // Adults may have experience in a few hobby skills.
        if (age >= 18) {

            int hobbies = random.nextInt(4);

            List<SkillType> candidates = new ArrayList<>(
                    List.of(
                            SkillType.COOKING,
                            SkillType.CARPENTRY,
                            SkillType.MECHANICS,
                            SkillType.AGRICULTURE,
                            SkillType.FITNESS,
                            SkillType.ELECTRONICS,
                            SkillType.SURVIVAL
                    )
            );

            Collections.shuffle(candidates, random);

            for (int i = 0; i < hobbies; i++) {

                skills.improve(
                        candidates.get(i),
                        10 + random.nextDouble() * 25
                );
            }
        }

        return skills;
    }
}
