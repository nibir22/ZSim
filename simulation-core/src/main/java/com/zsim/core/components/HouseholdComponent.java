package com.zsim.core.components;

import com.zsim.core.social.HouseholdType;

import java.util.Objects;

public record HouseholdComponent(
        long householdId,
        HouseholdType type
) implements Component {

    public HouseholdComponent {
        Objects.requireNonNull(type);
    }
}
