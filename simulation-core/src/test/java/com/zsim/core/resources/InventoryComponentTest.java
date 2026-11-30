package com.zsim.core.resources;

import com.zsim.core.components.InventoryComponent;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InventoryComponentTest {

    @Test
    void canAddResources() {
        InventoryComponent inventory =
                new InventoryComponent();

        inventory.add(ResourceType.FOOD, 10);
        inventory.add(ResourceType.FOOD, 5);

        assertEquals(
                15,
                inventory.getAmount(ResourceType.FOOD)
        );
    }

    @Test
    void canRemoveResources() {
        InventoryComponent inventory =
                new InventoryComponent();

        inventory.add(ResourceType.WATER, 20);

        int removed = inventory.remove(
                ResourceType.WATER, 5
        );

        assertEquals(5, removed);
        assertEquals(
                15,
                inventory.getAmount(ResourceType.WATER)
        );
    }

    @Test
    void cannotRemoveMoreThanAvailable() {
        InventoryComponent inventory =
                new InventoryComponent();

        inventory.add(ResourceType.ANTIBIOTICS, 3);

        int removed = inventory.remove(
                ResourceType.ANTIBIOTICS, 10
        );

        assertEquals(3, removed);
        assertTrue(inventory.isEmpty());
    }

    @Test
    void rejectsNegativeAmounts() {
        InventoryComponent inventory =
                new InventoryComponent();

        assertThrows(
                IllegalArgumentException.class,
                () -> inventory.add(ResourceType.FOOD, -5)
        );
    }
}