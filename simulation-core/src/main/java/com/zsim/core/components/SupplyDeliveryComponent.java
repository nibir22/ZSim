package com.zsim.core.components;

import com.zsim.core.resources.ResourceType;

import java.util.EnumMap;
import java.util.Map;

public final class SupplyDeliveryComponent
        implements Component {

    private Long destinationId;

    private final Map<ResourceType, Integer> pending =
            new EnumMap<>(ResourceType.class);

    private int completedTrips;
    private int completedDeliveries;

    private final Map<ResourceType, Integer> collected =
            new EnumMap<>(ResourceType.class);

    private final Map<ResourceType, Integer> delivered =
            new EnumMap<>(ResourceType.class);

    public void collect(
            ResourceType resource,
            int amount,
            Long shelterId
    ) {

        if (amount <= 0) {
            return;
        }

        completedTrips++;

        collected.merge(resource, amount, Integer::sum);

        if (shelterId != null) {

            destinationId = shelterId;

            pending.merge(
                    resource,
                    amount,
                    Integer::sum
            );
        }
    }

    public boolean hasDelivery() {

        return destinationId != null
                && !pending.isEmpty();
    }

    public long getDestinationId() {

        return destinationId == null
                ? -1
                : destinationId;
    }

    public Map<ResourceType, Integer> getPending() {

        return Map.copyOf(pending);
    }

    public void recordDelivered(
            ResourceType resource,
            int amount
    ) {

        if (amount > 0) {

            delivered.merge(
                    resource,
                    amount,
                    Integer::sum
            );
        }
    }

    public void complete() {

        completedDeliveries++;

        cancel();
    }

    public void cancel() {

        pending.clear();

        destinationId = null;
    }

    public int getCompletedTrips() {

        return completedTrips;
    }

    public int getCompletedDeliveries() {

        return completedDeliveries;
    }

    public Map<ResourceType, Integer> getCollected() {

        return Map.copyOf(collected);
    }

    public Map<ResourceType, Integer> getDelivered() {

        return Map.copyOf(delivered);
    }
}
