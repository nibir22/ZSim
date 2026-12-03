package com.zsim.core.events;

import com.zsim.core.components.PersonalHistoryComponent;
import com.zsim.core.components.HumanComponent;
import com.zsim.core.world.WorldState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

public final class EventChronicle {

    private static final int MAX_EVENTS = 20000;
    private static final int HIGHLIGHTS_PER_CATEGORY = 6;

    private final ArrayDeque<SimulationEvent> events =
            new ArrayDeque<>();

    private final Map<Long, EnumMap<EventCategory, List<SimulationEvent>>> highlights = new HashMap<>();

    private long totalEvents;

    public void publish(
            WorldState world,
            long time,
            EventCategory category,
            EventImportance importance,
            String description,
            long... agents
    ) {

        List<Long> participants =
                Arrays.stream(agents)
                        .boxed()
                        .distinct()
                        .toList();

        SimulationEvent event = new SimulationEvent(
                time,
                category,
                importance,
                description,
                participants
        );

        totalEvents++;
        if (importance == EventImportance.IMPORTANT || importance == EventImportance.CRITICAL) {
            archive(event);
        }

        if (importance != EventImportance.MINOR) {

            events.addFirst(event);

            while (events.size() > MAX_EVENTS) {

                events.removeLast();
            }
        }

        for (long id : participants) {

            world.getEntity(id).ifPresent(entity -> {

                if (!entity.hasComponent(
                        HumanComponent.class)) {

                    return;
                }

                PersonalHistoryComponent history =
                        entity.getComponent(
                                PersonalHistoryComponent.class
                        ).orElseGet(() -> {

                            var created =
                                    new PersonalHistoryComponent();

                            entity.addComponent(created);

                            return created;
                        });

                history.add(event);
            });
        }
    }

    private void archive(SimulationEvent event) {
        long day = event.time() / 86400 + 1;
        var categories = highlights.computeIfAbsent(day, ignored -> new EnumMap<>(EventCategory.class));
        List<SimulationEvent> bucket = categories.computeIfAbsent(event.category(), ignored -> new ArrayList<>());
        if (bucket.size() == HIGHLIGHTS_PER_CATEGORY) {
            // Keep the first milestone and favor critical events in the remaining slots.
            int oldestLowPriority = 1;
            for (int i = 2; i < bucket.size(); i++) {
                if (bucket.get(i).importance().ordinal() < bucket.get(oldestLowPriority).importance().ordinal()) {
                    oldestLowPriority = i;
                }
            }
            if (bucket.get(oldestLowPriority).importance().ordinal() <= event.importance().ordinal()) {
                bucket.remove(oldestLowPriority);
            }
        }
        if (bucket.size() < HIGHLIGHTS_PER_CATEGORY) {
            bucket.add(event);
        }
    }

    public List<SimulationEvent> getHighlights(long day) {
        var categories = highlights.get(day);
        return categories == null ? List.of() : categories.values().stream()
                .flatMap(List::stream)
                .sorted(Comparator.comparingLong(SimulationEvent::time))
                .toList();
    }

    public List<SimulationEvent> getEvents() {

        return List.copyOf(events);
    }

    public List<SimulationEvent> getMajorEvents() {

        return events.stream()
                .filter(event ->
                        event.importance()
                                == EventImportance.IMPORTANT
                        || event.importance()
                                == EventImportance.CRITICAL)
                .toList();
    }

    public List<SimulationEvent> getDay(long day) {

        return events.stream()
                .filter(event ->
                        event.time() / 86400 + 1 == day)
                .toList();
    }

    public long getTotalEvents() {

        return totalEvents;
    }
}
