package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.social.HouseholdType;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.buildings.BuildingTemplateRegistry;

import com.zsim.core.resources.ResourceType;
import com.zsim.core.survival.SurvivalConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class PopulationGenerator {

    private static final String[] FIRST_NAMES = {
            "James", "Daniel", "Michael", "Oliver",
            "Thomas", "William", "Noah", "Henry",
            "Emma", "Emily", "Sarah", "Olivia",
            "Sophia", "Charlotte", "Amelia", "Grace",
            "Alex", "Sam", "Taylor", "Jordan",
            "Jack", "Lucas", "Benjamin", "Ethan",
            "Robert", "George", "Arthur", "David",
            "Elizabeth", "Alice", "Isabella", "Chloe",
            "Hannah", "Jessica", "Mia", "Abigail",
            "Charlie", "Oscar", "Lily", "Eleanor"
    };

    private static final String[] LAST_NAMES = {
            "Miller", "Smith", "Johnson", "Brown",
            "Wilson", "Anderson", "Taylor", "Clark",
            "Walker", "Lewis", "Martin", "Harris",
            "Thompson", "Robinson", "White", "Young",
            "Baker", "Morgan", "Cooper", "Hall",
            "Wright", "King", "Green", "Adams",
            "Scott", "Hill", "Turner", "Campbell"
    };

    private final BuildingTemplateRegistry registry;

    private final HouseholdGenerator householdGenerator =
            new HouseholdGenerator();

    public PopulationGenerator(
            BuildingTemplateRegistry registry
    ) {
        this.registry = registry;
    }

    public int generate(
            WorldState world,
            int targetPopulation
    ) {

        if (targetPopulation < 0) {
            throw new IllegalArgumentException(
                    "Population cannot be negative."
            );
        }

        SeedManager seeds =
                new SeedManager(world.getSeed());

        long nextId = world.getEntities()
                .stream()
                .mapToLong(Entity::getId)
                .max()
                .orElse(0) + 1;

        List<Entity> residentialBuildings =
                new ArrayList<>();

        for (Entity entity : world.getEntities()) {

            BuildingComponent building = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            if (building == null) {
                continue;
            }

            boolean destroyed = entity
                    .getComponent(StructuralIntegrityComponent.class)
                    .map(StructuralIntegrityComponent::isDestroyed)
                    .orElse(false);

            if (destroyed) {
                continue;
            }

            int capacity = registry
                    .get(building.templateId())
                    .residentialCapacity();

            if (capacity > 0) {
                residentialBuildings.add(entity);
            }
        }

        Collections.shuffle(
                residentialBuildings,
                seeds.createRandom("population/residential-order")
        );

        int generated = 0;

        for (Entity buildingEntity : residentialBuildings) {

            int remaining = targetPopulation - generated;

            if (remaining <= 0) {
                break;
            }

            BuildingComponent building = buildingEntity
                    .getComponent(BuildingComponent.class)
                    .orElseThrow();

            PositionComponent position = buildingEntity
                    .getComponent(PositionComponent.class)
                    .orElseThrow();

            var template = registry.get(building.templateId());
            int units = template.residentialUnits();
            int unitCapacity = template.residentialCapacity() / units;
            int extraCapacity = template.residentialCapacity() % units;

            for (int unit = 0; unit < units && generated < targetPopulation; unit++) {
                int capacity = unitCapacity + (unit < extraCapacity ? 1 : 0);
                // Keep the first household's seeded identity for existing homes.
                long householdId = unit == 0 ? buildingEntity.getId() : nextId;
                int residents = populateHousehold(world, buildingEntity.getId(), building, position,
                        Math.min(capacity, targetPopulation - generated), seeds, householdId, nextId);
                nextId += residents;
                generated += residents;
            }
        }

        return generated;
    }

    private int populateHousehold(
            WorldState world, long buildingId, BuildingComponent building, PositionComponent position,
            int capacity, SeedManager seeds, long householdId, long firstId
    ) {

        Random householdRandom = seeds.createRandom(
                "population/household/" + householdId
        );

        HouseholdGenerator.HouseholdPlan plan =
                householdGenerator.generate(
                        capacity,
                        householdRandom
                );

        String familyName = LAST_NAMES[
                householdRandom.nextInt(
                        LAST_NAMES.length
                )
        ];

        List<Entity> members = new ArrayList<>();

        for (int i = 0; i < plan.ages().size(); i++) {

            long id = firstId + i;

            int age = plan.ages().get(i);

            Random random = seeds.createRandom(
                    "population/human/" + id
            );

            String firstName = FIRST_NAMES[
                    random.nextInt(FIRST_NAMES.length)
            ];

            String lastName = familyName;

            if (plan.type() == HouseholdType.ROOMMATES) {

                lastName = LAST_NAMES[
                        random.nextInt(LAST_NAMES.length)
                ];
            }

            Entity human = new Entity(id);

            human.addComponent(
                    new HumanComponent(
                            firstName,
                            lastName,
                            age
                    )
            );

            double x = position.x()
                    + random.nextDouble()
                    * building.width();

            double y = position.y()
                    + random.nextDouble()
                    * building.height();

            human.addComponent(
                    new PositionComponent(x, y)
            );

            human.addComponent(
                    new ResidenceComponent(
                            buildingId
                    )
            );

            human.addComponent(
                    new HouseholdComponent(
                            householdId,
                            plan.type()
                    )
            );

            human.addComponent(
                    new RelationshipComponent()
            );

            human.addComponent(
                    new HealthComponent()
            );

            human.addComponent(
                    new NeedsComponent(
                            random.nextDouble() * 30,
                            random.nextDouble() * 30,
                            random.nextDouble() * 30
                    )
            );

            double speed = generateMovementSpeed(
                    age, random
            );

            human.addComponent(
                    new MovementComponent(
                            speed,
                            seeds.deriveSeed(
                                    "movement/" + id
                            )
                    )
            );

            human.addComponent(
                    new NavigationComponent()
            );

            InventoryComponent inventory =
                    new InventoryComponent();

            inventory.add(
                    ResourceType.FOOD,
                    SurvivalConfig.STARTING_FOOD
            );

            inventory.add(
                    ResourceType.WATER,
                    SurvivalConfig.STARTING_WATER
            );

            human.addComponent(inventory);

            world.addEntity(human);

            members.add(human);
        }

        householdGenerator.establishRelationships(
                plan,
                members,
                householdRandom
        );
        return members.size();
    }

    private double generateMovementSpeed(
            int age,
            Random random
    ) {

        if (age < 3) {
            return 0.35 + random.nextDouble() * 0.25;
        }

        if (age < 6) {
            return 0.6 + random.nextDouble() * 0.4;
        }

        if (age < 13) {
            return 0.8 + random.nextDouble() * 0.5;
        }

        if (age >= 75) {
            return 0.6 + random.nextDouble() * 0.5;
        }

        if (age >= 65) {
            return 0.8 + random.nextDouble() * 0.5;
        }

        return 1.0 + random.nextDouble() * 0.6;
    }
}
