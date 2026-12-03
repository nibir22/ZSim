package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.social.HouseholdType;
import com.zsim.core.social.RelationshipType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class HouseholdGenerator {

    public record HouseholdPlan(
            HouseholdType type,
            List<Integer> ages
    ) {

        public HouseholdPlan {
            ages = List.copyOf(ages);
        }
    }

    public HouseholdPlan generate(
            int capacity,
            Random random
    ) {

        if (capacity <= 0) {
            throw new IllegalArgumentException(
                    "Household capacity must be positive."
            );
        }

        HouseholdType type = chooseType(
                capacity, random
        );

        List<Integer> ages = new ArrayList<>();

        switch (type) {

            case SINGLE -> {

                ages.add(adultAge(random));
            }

            case COUPLE -> {

                int firstAge = adultAge(random);

                int secondAge = clamp(
                        firstAge + random.nextInt(13) - 6,
                        18,
                        85
                );

                ages.add(firstAge);
                ages.add(secondAge);
            }

            case FAMILY -> {

                int parentAge = 25 + random.nextInt(31);

                int partnerAge = clamp(
                        parentAge + random.nextInt(11) - 5,
                        22,
                        60
                );

                ages.add(parentAge);
                ages.add(partnerAge);

                int children = 1 + random.nextInt(
                        Math.min(4, capacity - 2)
                );

                int maximumChildAge = Math.min(
                        17,
                        Math.min(parentAge, partnerAge) - 18
                );

                for (int i = 0; i < children; i++) {

                    ages.add(random.nextInt(
                            maximumChildAge + 1
                    ));
                }
            }

            case SINGLE_PARENT -> {

                int parentAge = 23 + random.nextInt(33);

                ages.add(parentAge);

                int children = 1 + random.nextInt(
                        Math.min(4, capacity - 1)
                );

                int maximumChildAge = Math.min(
                        17, parentAge - 18
                );

                for (int i = 0; i < children; i++) {

                    ages.add(random.nextInt(
                            maximumChildAge + 1
                    ));
                }
            }

            case ROOMMATES -> {

                int residents = 2 + random.nextInt(
                        Math.min(5, capacity) - 1
                );

                for (int i = 0; i < residents; i++) {
                    ages.add(18 + random.nextInt(38));
                }
            }

            case MULTIGENERATIONAL -> {

                int grandparentAge =
                        55 + random.nextInt(26);

                int parentAge = Math.min(
                        grandparentAge - 18,
                        30 + random.nextInt(16)
                );

                ages.add(grandparentAge);
                ages.add(parentAge);

                int children = 1 + random.nextInt(
                        Math.min(4, capacity - 2)
                );

                int maximumChildAge = Math.min(
                        17, parentAge - 18
                );

                for (int i = 0; i < children; i++) {

                    ages.add(random.nextInt(
                            maximumChildAge + 1
                    ));
                }
            }
        }

        return new HouseholdPlan(type, ages);
    }

    private HouseholdType chooseType(
            int capacity,
            Random random
    ) {

        if (capacity == 1) {
            return HouseholdType.SINGLE;
        }

        double roll = random.nextDouble();

        if (capacity == 2) {

            if (roll < 0.25) {
                return HouseholdType.SINGLE;
            }

            if (roll < 0.65) {
                return HouseholdType.COUPLE;
            }

            if (roll < 0.85) {
                return HouseholdType.SINGLE_PARENT;
            }

            return HouseholdType.ROOMMATES;
        }

        if (roll < 0.17) {
            return HouseholdType.SINGLE;
        }

        if (roll < 0.37) {
            return HouseholdType.COUPLE;
        }

        if (roll < 0.70) {
            return HouseholdType.FAMILY;
        }

        if (roll < 0.82) {
            return HouseholdType.SINGLE_PARENT;
        }

        if (roll < 0.92) {
            return HouseholdType.ROOMMATES;
        }

        return HouseholdType.MULTIGENERATIONAL;
    }

    public void establishRelationships(
            HouseholdPlan plan,
            List<Entity> members,
            Random random
    ) {

        if (members.size() != plan.ages().size()) {
            throw new IllegalArgumentException(
                    "Household members do not match the plan."
            );
        }

        for (Entity member : members) {

            if (!member.hasComponent(
                    RelationshipComponent.class)) {

                member.addComponent(
                        new RelationshipComponent()
                );
            }
        }

        switch (plan.type()) {

            case SINGLE -> {
                // No household relationships.
            }

            case COUPLE -> {

                connect(
                        members.get(0),
                        members.get(1),
                        RelationshipType.PARTNER,
                        familyAffinity(random)
                );
            }

            case FAMILY -> {

                Entity parentOne = members.get(0);
                Entity parentTwo = members.get(1);

                connect(
                        parentOne,
                        parentTwo,
                        RelationshipType.PARTNER,
                        familyAffinity(random)
                );

                for (int i = 2; i < members.size(); i++) {

                    Entity child = members.get(i);

                    connect(
                            parentOne,
                            child,
                            RelationshipType.CHILD,
                            familyAffinity(random)
                    );

                    connect(
                            parentTwo,
                            child,
                            RelationshipType.CHILD,
                            familyAffinity(random)
                    );
                }

                connectSiblings(members, 2, random);
            }

            case SINGLE_PARENT -> {

                Entity parent = members.getFirst();

                for (int i = 1; i < members.size(); i++) {

                    connect(
                            parent,
                            members.get(i),
                            RelationshipType.CHILD,
                            familyAffinity(random)
                    );
                }

                connectSiblings(members, 1, random);
            }

            case ROOMMATES -> {

                for (int i = 0; i < members.size(); i++) {

                    for (int j = i + 1;
                         j < members.size(); j++) {

                        connect(
                                members.get(i),
                                members.get(j),
                                RelationshipType.ROOMMATE,
                                0.4 + random.nextDouble() * 0.5
                        );
                    }
                }
            }

            case MULTIGENERATIONAL -> {

                Entity grandparent = members.get(0);
                Entity parent = members.get(1);

                connect(
                        grandparent,
                        parent,
                        RelationshipType.CHILD,
                        familyAffinity(random)
                );

                for (int i = 2; i < members.size(); i++) {

                    Entity child = members.get(i);

                    connect(
                            parent,
                            child,
                            RelationshipType.CHILD,
                            familyAffinity(random)
                    );

                    connect(
                            grandparent,
                            child,
                            RelationshipType.GRANDCHILD,
                            familyAffinity(random)
                    );
                }

                connectSiblings(members, 2, random);
            }
        }
    }

    private void connectSiblings(
            List<Entity> members,
            int firstChildIndex,
            Random random
    ) {

        for (int i = firstChildIndex;
             i < members.size(); i++) {

            for (int j = i + 1;
                 j < members.size(); j++) {

                connect(
                        members.get(i),
                        members.get(j),
                        RelationshipType.SIBLING,
                        familyAffinity(random)
                );
            }
        }
    }

    private void connect(
            Entity first,
            Entity second,
            RelationshipType type,
            double affinity
    ) {

        first.getComponent(RelationshipComponent.class)
                .orElseThrow()
                .addRelationship(
                        second.getId(),
                        type,
                        affinity
                );

        second.getComponent(RelationshipComponent.class)
                .orElseThrow()
                .addRelationship(
                        first.getId(),
                        type.reciprocal(),
                        affinity
                );
    }

    private double familyAffinity(Random random) {

        // Most relatives start with positive relationships,
        // but some families have weaker emotional bonds.
        if (random.nextDouble() < 0.10) {
            return 0.15 + random.nextDouble() * 0.40;
        }

        return 0.60 + random.nextDouble() * 0.40;
    }

    private int adultAge(Random random) {

        double roll = random.nextDouble();

        if (roll < 0.25) {
            return 18 + random.nextInt(12);
        }

        if (roll < 0.65) {
            return 30 + random.nextInt(20);
        }

        if (roll < 0.85) {
            return 50 + random.nextInt(15);
        }

        return 65 + random.nextInt(21);
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
