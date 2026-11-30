package com.zsim.core.components;

import com.zsim.core.resources.ResourceType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class InventoryComponent implements Component {

    private final Map<ResourceType, Integer> resources =
            new EnumMap<>(ResourceType.class);

    public void add(ResourceType type, int amount) {
        validate(type, amount);

        if (amount == 0) {
            return;
        }

        resources.merge(type, amount, Math::addExact);
    }

    public int remove(ResourceType type, int amount) {
        validate(type, amount);

        int available = getAmount(type);
        int removed = Math.min(available, amount);
        int remaining = available - removed;

        if (remaining == 0) {
            resources.remove(type);
        } else {
            resources.put(type, remaining);
        }

        return removed;
    }

    public int getAmount(ResourceType type) {
        Objects.requireNonNull(type);
        return resources.getOrDefault(type, 0);
    }

    public boolean has(ResourceType type, int amount) {
        validate(type, amount);
        return getAmount(type) >= amount;
    }

    public boolean isEmpty() {
        return resources.isEmpty();
    }

    public void clear() {
        resources.clear();
    }

    public Map<ResourceType, Integer> getResources() {
        return Map.copyOf(resources);
    }

    private void validate(ResourceType type, int amount) {
        Objects.requireNonNull(type);

        if (amount < 0) {
            throw new IllegalArgumentException(
                    "Resource amount cannot be negative."
            );
        }
    }
}
