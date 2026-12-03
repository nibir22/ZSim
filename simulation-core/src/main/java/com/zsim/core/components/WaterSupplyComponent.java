package com.zsim.core.components;

public record WaterSupplyComponent(
        boolean municipalConnection,
        boolean well
) implements Component {

    public WaterSupplyComponent(boolean municipalConnection) {
        this(municipalConnection, false);
    }
}
