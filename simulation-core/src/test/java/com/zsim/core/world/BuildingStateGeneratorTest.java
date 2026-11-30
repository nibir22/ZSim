package com.zsim.core.world;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.world.buildings.*;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BuildingStateGeneratorTest {

    private final BuildingTemplate template =
            DefaultBuildingTemplates.createRegistry()
                    .get("hospital_medium");

    @Test
    void preOutbreakBuildingRemainsIntact() {

        SeedManager seeds = new SeedManager(12345);

        Entity building = new BuildingFactory(seeds)
                .create(1, template, 100, 100);

        var originalResources = building
                .getComponent(InventoryComponent.class)
                .orElseThrow()
                .getResources();

        new BuildingStateGenerator(seeds)
                .generate(building, template, 0);

        assertEquals(100.0, building
                .getComponent(StructuralIntegrityComponent.class)
                .orElseThrow()
                .getIntegrity());

        assertFalse(building
                .getComponent(BuildingConditionComponent.class)
                .orElseThrow()
                .isPreviouslyLooted());

        assertEquals(originalResources, building
                .getComponent(InventoryComponent.class)
                .orElseThrow()
                .getResources());
    }

    @Test
    void sameSeedProducesSameBuildingState() {

        SeedManager seeds = new SeedManager(12345);

        BuildingFactory factory =
                new BuildingFactory(seeds);

        BuildingStateGenerator generator =
                new BuildingStateGenerator(seeds);

        Entity first = factory.create(
                1, template, 100, 100
        );

        Entity second = factory.create(
                1, template, 100, 100
        );

        generator.generate(first, template, 30);
        generator.generate(second, template, 30);

        assertEquals(
                first.getComponent(InventoryComponent.class)
                        .orElseThrow().getResources(),
                second.getComponent(InventoryComponent.class)
                        .orElseThrow().getResources()
        );

        assertEquals(
                first.getComponent(StructuralIntegrityComponent.class)
                        .orElseThrow().getIntegrity(),
                second.getComponent(StructuralIntegrityComponent.class)
                        .orElseThrow().getIntegrity()
        );

        assertEquals(
                first.getComponent(BuildingHistoryComponent.class)
                        .orElseThrow().getHistory(),
                second.getComponent(BuildingHistoryComponent.class)
                        .orElseThrow().getHistory()
        );
    }

    @Test
    void destroyedBuildingsHaveNoResourcesOrFortifications() {

        SeedManager seeds = new SeedManager(12345);

        BuildingFactory factory =
                new BuildingFactory(seeds);

        BuildingStateGenerator generator =
                new BuildingStateGenerator(seeds);

        int destroyed = 0;

        for (int id = 1; id <= 500; id++) {

            Entity building = factory.create(
                    id, template, 100, 100
            );

            generator.generate(building, template, 100);

            if (building
                    .getComponent(StructuralIntegrityComponent.class)
                    .orElseThrow().isDestroyed()) {

                destroyed++;

                assertTrue(building
                        .getComponent(InventoryComponent.class)
                        .orElseThrow().isEmpty());

                assertFalse(building
                        .getComponent(FortificationComponent.class)
                        .orElseThrow().isBarricaded());

                assertFalse(building
                        .getComponent(FortificationComponent.class)
                        .orElseThrow().isFenced());
            }
        }

        assertTrue(destroyed > 0);
    }
}
