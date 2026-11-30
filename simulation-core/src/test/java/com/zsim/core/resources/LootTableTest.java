package com.zsim.core.resources;

import com.zsim.core.components.InventoryComponent;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class LootTableTest {

    @Test
    void sameSeedProducesSameInventory() {
        LootTable table = new LootTable(
                List.of(
                        new LootEntry(
                                ResourceType.FOOD,
                                0.9,
                                10,
                                100
                        ),
                        new LootEntry(
                                ResourceType.ANTIBIOTICS,
                                0.5,
                                1,
                                20
                        )
                )
        );

        InventoryComponent first =
                table.generate(new Random(12345));

        InventoryComponent second =
                table.generate(new Random(12345));

        assertEquals(
                first.getResources(),
                second.getResources()
        );
    }

    @Test
    void zeroProbabilityProducesNoResource() {
        LootTable table = new LootTable(
                List.of(
                        new LootEntry(
                                ResourceType.FOOD,
                                0,
                                10,
                                100
                        )
                )
        );

        assertTrue(
                table.generate(new Random(123)).isEmpty()
        );
    }

    @Test
    void guaranteedLootIsWithinRange() {
        LootEntry entry = new LootEntry(
                ResourceType.WATER,
                1,
                10,
                50
        );

        int amount = entry.generateAmount(
                new Random(123)
        );

        assertTrue(amount >= 10 && amount <= 50);
    }
}