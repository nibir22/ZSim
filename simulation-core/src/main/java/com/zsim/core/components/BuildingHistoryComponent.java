package com.zsim.core.components;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class BuildingHistoryComponent
        implements Component {

    public record HistoryEntry(
            long day,
            String description
    ) {
    }

    private final List<HistoryEntry> history =
            new ArrayList<>();

    public void addEvent(long day, String description) {

        if (day < 0) {
            throw new IllegalArgumentException(
                    "Day cannot be negative."
            );
        }

        history.add(new HistoryEntry(
                day,
                Objects.requireNonNull(description)
        ));
    }

    public List<HistoryEntry> getHistory() {
        return List.copyOf(history);
    }
}
