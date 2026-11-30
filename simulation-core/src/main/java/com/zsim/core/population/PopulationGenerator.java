package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.buildings.BuildingTemplateRegistry;

import java.util.Random;

public final class PopulationGenerator {

    private static final String[] FIRST_NAMES = {
            "James", "Daniel", "Michael", "Oliver",
            "Thomas", "William", "Noah", "Henry",
            "Emma", "Emily", "Sarah", "Olivia",
            "Sophia", "Charlotte", "Amelia", "Grace",
            "Alex", "Sam", "Taylor", "Jordan"
    };

    private static final String[] LAST_NAMES = {
            "Miller", "Smith", "Johnson", "Brown",
            "Wilson", "Anderson", "Taylor", "Clark",
            "Walker", "Lewis", "Martin", "Harris",
            "Thompson", "Robinson", "White", "Young"
    };

    private final BuildingTemplateRegistry registry;

    public PopulationGenerator(BuildingTemplateRegistry registry) {
        this.registry = registry;
    }

    public int generate(WorldState world, int targetPopulation) {

        if (targetPopulation < 0) {
            throw new IllegalArgumentException(
                    "Population cannot be negative."
            );
        }

        SeedManager seeds = new SeedManager(world.getSeed());

        long nextId = world.getEntities().stream()
                .mapToLong(Entity::getId)
                .max()
                .orElse(0) + 1;

        int generated = 0;

        for (Entity buildingEntity : world.getEntities()) {

            if (generated >= targetPopulation) {
                break;
            }

            BuildingComponent building = buildingEntity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            if (building == null) {
                continue;
            }

            boolean destroyed = buildingEntity
                    .getComponent(StructuralIntegrityComponent.class)
                    .map(StructuralIntegrityComponent::isDestroyed)
                    .orElse(false);

            if (destroyed) {
                continue;
            }

            int capacity = registry.get(building.templateId())
                    .residentialCapacity();

            if (capacity <= 0) {
                continue;
            }

            PositionComponent position = buildingEntity
                    .getComponent(PositionComponent.class)
                    .orElseThrow();

            Random householdRandom = seeds.createRandom(
                    "population/household/" + buildingEntity.getId()
            );

            String familyName = LAST_NAMES[
                    householdRandom.nextInt(LAST_NAMES.length)
            ];

            int residents = 1 + householdRandom.nextInt(capacity);

            for (int i = 0;
                 i < residents && generated < targetPopulation;
                 i++) {

                long id = nextId++;

                Random random = seeds.createRandom(
                        "population/human/" + id
                );

                Entity human = new Entity(id);

                String firstName = FIRST_NAMES[
                        random.nextInt(FIRST_NAMES.length)
                ];

                int age = 5 + random.nextInt(81);

                human.addComponent(new HumanComponent(
                        firstName,
                        familyName,
                        age
                ));

                double x = position.x()
                        + random.nextDouble() * building.width();

                double y = position.y()
                        + random.nextDouble() * building.height();

                human.addComponent(new PositionComponent(x, y));

                human.addComponent(new ResidenceComponent(
                        buildingEntity.getId()
                ));

                human.addComponent(new HealthComponent());

                human.addComponent(new NeedsComponent(
                        random.nextDouble() * 30,
                        random.nextDouble() * 30,
                        random.nextDouble() * 30
                ));

                double speed = 0.8 + random.nextDouble() * 0.8;

                human.addComponent(new MovementComponent(
                        speed,
                        seeds.deriveSeed("movement/" + id)
                ));

                human.addComponent(new InventoryComponent());
                human.addComponent(new NavigationComponent());

                world.addEntity(human);

                generated++;
            }
        }

        return generated;
    }
}
