
package com.zsim.core.resources;

import com.zsim.core.components.InventoryComponent;

import java.util.List;
import java.util.Objects;
import java.util.Random;

public final class LootTable {

    private final List<LootEntry> entries;

    public LootTable(List<LootEntry> entries) {
        this.entries = List.copyOf(entries);
    }

    public InventoryComponent generate(Random random) {
        Objects.requireNonNull(random);

        InventoryComponent inventory =
                new InventoryComponent();

        for (LootEntry entry : entries) {
            int amount = entry.generateAmount(random);

            if (amount > 0) {
                inventory.add(
                        entry.resourceType(),
                        amount
                );
            }
        }

        return inventory;
    }

    public List<LootEntry> getEntries() {
        return entries;
    }
}
