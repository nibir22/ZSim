package com.zsim.core.components;

public record BarricadePressureComponent(
        long buildingId,
        long simulationTime
) implements Component {
}
