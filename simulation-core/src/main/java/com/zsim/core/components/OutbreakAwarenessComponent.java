package com.zsim.core.components;

public record OutbreakAwarenessComponent(
        long awarenessTime,
        String reason
) implements Component {
}
