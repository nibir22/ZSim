package com.zsim.core.components;

import com.zsim.core.resources.ResourceType;

import java.util.*;

public final class BuildingKnowledgeComponent
        implements Component {

    private static final int MAX_KNOWN_BUILDINGS = 128;
    private static final long SUPPLY_MEMORY = 6 * 3600;

    public record SupplySighting(long buildingId, ResourceType resource, int amount, long observedAt, boolean firsthand) {
    }

    private record SearchKey(
            long buildingId,
            ResourceType resource
    ) {
    }

    private final Set<Long> knownBuildings =
            new LinkedHashSet<>();

    private final Map<SearchKey, Long> failedSearches =
            new HashMap<>();

    private final Map<SearchKey, SupplySighting> supplySightings = new HashMap<>();

    public SupplySighting freshSupply(long id, ResourceType resource, long time) {
        SupplySighting sighting = supplySightings.get(new SearchKey(id, resource));
        return sighting == null || time - sighting.observedAt() >= SUPPLY_MEMORY ? null : sighting;
    }

    public SupplySighting newestSupplyTip(long time) {
        return supplySightings.values().stream()
                .filter(sighting -> sighting.firsthand() && sighting.amount() > 0
                        && time - sighting.observedAt() < SUPPLY_MEMORY
                        && (sighting.resource() == ResourceType.FOOD || sighting.resource() == ResourceType.WATER))
                .min(Comparator.comparingLong(SupplySighting::observedAt).reversed()
                        .thenComparingLong(SupplySighting::buildingId).thenComparing(SupplySighting::resource))
                .orElse(null);
    }

    public void observeSupply(long id, ResourceType resource, int amount, long time) {
        learn(id);
        if (knows(id)) {
            supplySightings.put(new SearchKey(id, resource), new SupplySighting(id, resource, amount, time, true));
        }
    }

    public boolean couldUseTip(SupplySighting tip, long time) {
        if (!knows(tip.buildingId()) && knownBuildings.size() >= MAX_KNOWN_BUILDINGS) {
            return false;
        }
        SupplySighting existing = freshSupply(tip.buildingId(), tip.resource(), time);
        return existing == null || existing.observedAt() < tip.observedAt();
    }

    public void hearSupplyTip(SupplySighting tip, long time) {
        if (couldUseTip(tip, time)) {
            learn(tip.buildingId());
            supplySightings.put(new SearchKey(tip.buildingId(), tip.resource()),
                    new SupplySighting(tip.buildingId(), tip.resource(), tip.amount(), tip.observedAt(), false));
        }
    }

    public void learn(long buildingId) {

        if (knownBuildings.contains(buildingId)) {
            return;
        }

        if (knownBuildings.size()
                >= MAX_KNOWN_BUILDINGS) {

            return;
        }

        knownBuildings.add(buildingId);
    }

    public boolean knows(long buildingId) {
        return knownBuildings.contains(buildingId);
    }

    public Set<Long> getKnownBuildings() {

        return Collections.unmodifiableSet(
                knownBuildings
        );
    }

    public void rememberFailure(
            long buildingId,
            ResourceType resource,
            long retryAfter
    ) {

        failedSearches.put(
                new SearchKey(buildingId, resource),
                retryAfter
        );
    }

    public boolean canSearch(
            long buildingId,
            ResourceType resource,
            long time
    ) {

        return time >= failedSearches.getOrDefault(
                new SearchKey(buildingId, resource),
                0L
        );
    }

    public void forgetExpiredFailures(long time) {

        supplySightings.values().removeIf(sighting -> time - sighting.observedAt() >= SUPPLY_MEMORY);
        failedSearches.entrySet().removeIf(
                entry -> entry.getValue() <= time
        );
    }
}
