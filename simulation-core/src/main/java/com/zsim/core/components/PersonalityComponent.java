package com.zsim.core.components;

import com.zsim.core.personality.PersonalityAttribute;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class PersonalityComponent implements Component {

    private final Map<PersonalityAttribute, Double> attributes =
            new EnumMap<>(PersonalityAttribute.class);

    public PersonalityComponent() {

        for (PersonalityAttribute attribute :
                PersonalityAttribute.values()) {

            attributes.put(attribute, 0.5);
        }
    }

    public double get(PersonalityAttribute attribute) {
        return attributes.get(
                Objects.requireNonNull(attribute)
        );
    }

    public void set(
            PersonalityAttribute attribute,
            double value
    ) {

        if (!Double.isFinite(value)
                || value < 0
                || value > 1) {

            throw new IllegalArgumentException(
                    "Personality must be between 0 and 1."
            );
        }

        attributes.put(
                Objects.requireNonNull(attribute),
                value
        );
    }

    public void modify(
            PersonalityAttribute attribute,
            double change
    ) {

        if (!Double.isFinite(change)) {
            throw new IllegalArgumentException(
                    "Invalid personality change."
            );
        }

        set(attribute, Math.max(
                0, Math.min(1, get(attribute) + change)
        ));
    }

    public Map<PersonalityAttribute, Double> getAttributes() {
        return Map.copyOf(attributes);
    }
}
