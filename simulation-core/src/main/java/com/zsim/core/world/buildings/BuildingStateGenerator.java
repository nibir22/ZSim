package com.zsim.core.world.buildings;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.resources.ResourceType;

import java.util.Objects;
import java.util.Random;

public final class BuildingStateGenerator {

    private final SeedManager seedManager;

    public BuildingStateGenerator(SeedManager seedManager) {
        this.seedManager = Objects.requireNonNull(seedManager);
    }

    public void generate(
            Entity entity,
            BuildingTemplate template,
            int outbreakAge
    ) {

        if (outbreakAge < 0) {
            throw new IllegalArgumentException(
                    "Outbreak age cannot be negative."
            );
        }

        Random random = seedManager.createRandom(
                "building-state/" + entity.getId()
        );

        StructuralIntegrityComponent structure = entity
                .getComponent(StructuralIntegrityComponent.class)
                .orElseThrow();

        FortificationComponent fortification = entity
                .getComponent(FortificationComponent.class)
                .orElseThrow();

        InventoryComponent inventory = entity
                .getComponent(InventoryComponent.class)
                .orElseThrow();

        BuildingConditionComponent condition =
                new BuildingConditionComponent();

        BuildingHistoryComponent history =
                new BuildingHistoryComponent();

        entity.addComponent(condition);
        entity.addComponent(history);

        history.addEvent(0, "Building initialized.");

        if (outbreakAge == 0) {
            return;
        }

        double fireProbability =
                Math.min(0.35, outbreakAge * 0.006);

        double lootProbability =
                Math.min(0.95, outbreakAge * 0.035);

        double damageProbability =
                Math.min(0.70, outbreakAge * 0.015);

        double fortificationProbability =
                Math.min(0.40, outbreakAge * 0.012);

        switch (template.type()) {

            case HOSPITAL, PHARMACY ->
                    lootProbability *= 1.4;

            case POLICE_STATION ->
                    fortificationProbability *= 2.0;

            case FARM ->
                    lootProbability *= 0.5;

            case WAREHOUSE, SUPERMARKET ->
                    lootProbability *= 1.3;

            default -> {
            }
        }

        if (random.nextDouble() < damageProbability) {

            int damage = 10 + random.nextInt(31);

            structure.damage(damage);

            history.addEvent(
                    outbreakAge,
                    "Building sustained structural damage."
            );
        }

        if (random.nextDouble() < lootProbability) {

            condition.setPreviouslyLooted(true);

            double lossFraction =
                    0.40 + random.nextDouble() * 0.60;

            removeResources(inventory, lossFraction);

            history.addEvent(
                    outbreakAge,
                    "Building was previously looted."
            );
        }

        if (random.nextDouble() < fireProbability) {

            condition.setFireDamaged(true);

            int damage = 50 + random.nextInt(51);

            structure.damage(damage);

            removeResources(
                    inventory,
                    0.75 + random.nextDouble() * 0.25
            );

            history.addEvent(
                    outbreakAge,
                    "Building suffered fire damage."
            );
        }

        if (structure.isDestroyed()) {

            inventory.clear();

            history.addEvent(
                    outbreakAge,
                    "Building was destroyed."
            );

            return;
        }

        if (!condition.isFireDamaged()
                && structure.getIntegrity() >= 60
                && random.nextDouble()
                < fortificationProbability) {

            fortification.setBarricaded(true);

            history.addEvent(
                    outbreakAge,
                    "Barricades were constructed."
            );

            if (template.type() == BuildingType.POLICE_STATION
                    || random.nextDouble() < 0.30) {

                fortification.setFenced(true);

                history.addEvent(
                        outbreakAge,
                        "Protective perimeter was established."
                );
            }
        }
    }

    private void removeResources(
            InventoryComponent inventory,
            double fraction
    ) {

        for (ResourceType type : ResourceType.values()) {

            int amount = inventory.getAmount(type);

            int removed = (int) Math.ceil(
                    amount * fraction
            );

            inventory.remove(type, removed);
        }
    }
}
