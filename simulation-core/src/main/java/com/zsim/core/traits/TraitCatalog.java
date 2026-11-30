package com.zsim.core.traits;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TraitCatalog {

    private final Map<String, TraitDefinition> definitions =
            new LinkedHashMap<>();

    public TraitCatalog(List<TraitDefinition> traits) {

        for (TraitDefinition trait : traits) {

            if (definitions.putIfAbsent(
                    trait.id(), trait
            ) != null) {

                throw new IllegalArgumentException(
                        "Duplicate trait: " + trait.id()
                );
            }
        }

        for (TraitDefinition trait : definitions.values()) {

            for (String incompatible :
                    trait.incompatibleTraits()) {

                if (!definitions.containsKey(incompatible)) {
                    throw new IllegalArgumentException(
                            "Unknown incompatible trait: "
                                    + incompatible
                    );
                }
            }
        }
    }

    public TraitDefinition get(String id) {

        TraitDefinition trait = definitions.get(id);

        if (trait == null) {
            throw new IllegalArgumentException(
                    "Unknown trait: " + id
            );
        }

        return trait;
    }

    public Collection<TraitDefinition> getAll() {
        return List.copyOf(definitions.values());
    }

    public int size() {
        return definitions.size();
    }
}
