package com.zsim.core.components;

public record EvacuatedComponent(long time, String exitName) implements Component {
}
