package com.zsim.core.components;

import com.zsim.core.traits.TraitDefinition;
import com.zsim.core.traits.TraitModifier;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TraitComponent implements Component {

    private final Map<String, TraitDefinition> traits =
            new LinkedHashMap<>();

    public boolean canAdd(TraitDefinition candidate) {

        if (traits.containsKey(candidate.id())) {
            return false;
        }

        for (TraitDefinition existing : traits.values()) {

            if (existing.incompatibleTraits()
                    .contains(candidate.id())
                    || candidate.incompatibleTraits()
                    .contains(existing.id())) {

                return false;
            }
        }

        return true;
    }

    public boolean add(TraitDefinition trait) {

        if (!canAdd(trait)) {
            return false;
        }

        traits.put(trait.id(), trait);

        return true;
    }

    public void remove(String id) {
        traits.remove(id);
    }

    public boolean hasTrait(String id) {
        return traits.containsKey(id);
    }

    public int size() {
        return traits.size();
    }

    public double getModifier(TraitModifier modifier) {

        double result = 1.0;

        for (TraitDefinition trait : traits.values()) {

            result *= trait.modifiers()
                    .getOrDefault(modifier, 1.0);
        }

        return result;
    }

    public Collection<TraitDefinition> getTraits() {
        return List.copyOf(traits.values());
    }
}
