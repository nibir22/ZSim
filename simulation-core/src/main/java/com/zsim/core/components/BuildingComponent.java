package com.zsim.core.components;

public record BuildingComponent(
        String templateId,
        String name,
        double width,
        double height
) implements Component {
}
