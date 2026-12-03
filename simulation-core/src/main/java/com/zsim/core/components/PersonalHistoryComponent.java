package com.zsim.core.components;

import com.zsim.core.events.SimulationEvent;

import java.util.ArrayDeque;
import java.util.List;

public final class PersonalHistoryComponent
        implements Component {

    private static final int MAX_EVENTS = 500;

    private final ArrayDeque<SimulationEvent> events =
            new ArrayDeque<>();

    private long totalEvents;

    public void add(SimulationEvent event) {

        events.addFirst(event);

        totalEvents++;

        while (events.size() > MAX_EVENTS) {

            events.removeLast();
        }
    }

    public List<SimulationEvent> getEvents() {

        return List.copyOf(events);
    }

    public long getTotalEvents() {

        return totalEvents;
    }

    public int size() {

        return events.size();
    }
}
