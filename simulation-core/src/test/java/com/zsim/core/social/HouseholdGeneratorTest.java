package com.zsim.core.social;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.population.HouseholdGenerator;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class HouseholdGeneratorTest {

    private final HouseholdGenerator generator =
            new HouseholdGenerator();

    @Test
    void householdsRespectCapacity() {

        for (int capacity = 1; capacity <= 10; capacity++) {

            for (int seed = 0; seed < 1000; seed++) {

                var plan = generator.generate(
                        capacity,
                        new Random(seed)
                );

                assertFalse(plan.ages().isEmpty());

                assertTrue(
                        plan.ages().size() <= capacity
                );
            }
        }
    }

    @Test
    void everyHouseholdContainsAnAdult() {

        for (int seed = 0; seed < 1000; seed++) {

            var plan = generator.generate(
                    4, new Random(seed)
            );

            assertTrue(
                    plan.ages().stream()
                            .anyMatch(age -> age >= 18)
            );
        }
    }

    @Test
    void singlePersonHouseholdsContainAdults() {

        for (int seed = 0; seed < 100; seed++) {

            var plan = generator.generate(
                    1, new Random(seed)
            );

            assertEquals(
                    HouseholdType.SINGLE,
                    plan.type()
            );

            assertEquals(1, plan.ages().size());

            assertTrue(plan.ages().getFirst() >= 18);
        }
    }

    @Test
    void sameSeedProducesSameHousehold() {

        assertEquals(
                generator.generate(4, new Random(12345)),
                generator.generate(4, new Random(12345))
        );
    }

    @Test
    void familyRelationshipsAreReciprocal() {

        var plan = new HouseholdGenerator.HouseholdPlan(
                HouseholdType.FAMILY,
                List.of(40, 38, 12, 8)
        );

        List<Entity> members = createMembers(plan);

        generator.establishRelationships(
                plan,
                members,
                new Random(12345)
        );

        for (Entity human : members) {

            RelationshipComponent relationships = human
                    .getComponent(RelationshipComponent.class)
                    .orElseThrow();

            for (Relationship relationship :
                    relationships.getRelationships()) {

                Entity target = members.stream()
                        .filter(entity ->
                                entity.getId()
                                        == relationship.getTargetId())
                        .findFirst()
                        .orElseThrow();

                Relationship reciprocal = target
                        .getComponent(RelationshipComponent.class)
                        .orElseThrow()
                        .getRelationship(human.getId())
                        .orElseThrow();

                assertEquals(
                        relationship.getType().reciprocal(),
                        reciprocal.getType()
                );

                assertEquals(
                        relationship.getAffinity(),
                        reciprocal.getAffinity()
                );
            }
        }
    }

    @Test
    void parentAndChildAgeDifferenceIsPlausible() {

        Random random = new Random(12345);

        for (int i = 0; i < 1000; i++) {

            var plan = generator.generate(6, random);

            List<Entity> members = createMembers(plan);

            generator.establishRelationships(
                    plan,
                    members,
                    random
            );

            for (Entity human : members) {

                int age = human
                        .getComponent(HumanComponent.class)
                        .orElseThrow()
                        .age();

                var relationships = human
                        .getComponent(RelationshipComponent.class)
                        .orElseThrow();

                for (Relationship relationship :
                        relationships.getRelationships(
                                RelationshipType.CHILD
                        )) {

                    Entity child = members.stream()
                            .filter(e -> e.getId()
                                    == relationship.getTargetId())
                            .findFirst()
                            .orElseThrow();

                    int childAge = child
                            .getComponent(HumanComponent.class)
                            .orElseThrow()
                            .age();

                    assertTrue(age - childAge >= 18);
                }
            }
        }
    }

    @Test
    void relationshipAffinityCanChangeIndependently() {

        var plan = new HouseholdGenerator.HouseholdPlan(
                HouseholdType.COUPLE,
                List.of(40, 38)
        );

        List<Entity> members = createMembers(plan);

        generator.establishRelationships(
                plan,
                members,
                new Random(12345)
        );

        Relationship first = members.get(0)
                .getComponent(RelationshipComponent.class)
                .orElseThrow()
                .getRelationship(2)
                .orElseThrow();

        Relationship second = members.get(1)
                .getComponent(RelationshipComponent.class)
                .orElseThrow()
                .getRelationship(1)
                .orElseThrow();

        double original = second.getAffinity();

        first.modifyAffinity(-0.2);

        assertEquals(original, second.getAffinity());

        assertNotEquals(
                first.getAffinity(),
                second.getAffinity()
        );
    }

    @Test
    void affinityIsClamped() {

        Relationship relationship = new Relationship(
                2,
                RelationshipType.FRIEND,
                0.5
        );

        relationship.modifyAffinity(5);

        assertEquals(1.0, relationship.getAffinity());

        relationship.modifyAffinity(-5);

        assertEquals(0.0, relationship.getAffinity());
    }

    private List<Entity> createMembers(
            HouseholdGenerator.HouseholdPlan plan
    ) {

        List<Entity> members = new ArrayList<>();

        for (int i = 0; i < plan.ages().size(); i++) {

            Entity human = new Entity(i + 1);

            human.addComponent(
                    new HumanComponent(
                            "Test" + i,
                            "Family",
                            plan.ages().get(i)
                    )
            );

            members.add(human);
        }

        return members;
    }
}
