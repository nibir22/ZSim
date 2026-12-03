package com.zsim.core.events;

import java.util.List;

public record SimulationEvent(
        long time,
        EventCategory category,
        EventImportance importance,
        String description,
        List<Long> involvedAgents
) {

    public SimulationEvent {

        involvedAgents = List.copyOf(involvedAgents);
    }
}
