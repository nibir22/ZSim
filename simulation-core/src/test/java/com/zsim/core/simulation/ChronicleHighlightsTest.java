package com.zsim.core.simulation;

import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChronicleHighlightsTest {

    @Test
    void dayHighlightsKeepEarlyAndCriticalEventsAfterTheRecentLogRollsOver() {
        var world = new WorldState("Chronicle", 1, new TileMap(4, 4, 10));
        var events = new EventChronicle();
        events.publish(world, 20, EventCategory.SOCIAL, EventImportance.IMPORTANT, "First warning");
        events.publish(world, 40, EventCategory.SOCIAL, EventImportance.CRITICAL, "Major loss");
        for (int i = 0; i < 50; i++) {
            events.publish(world, 60 + i, EventCategory.SOCIAL, EventImportance.IMPORTANT, "Warning " + i);
        }
        for (int i = 0; i < 21_000; i++) {
            events.publish(world, 86400 + i, EventCategory.SOCIAL, EventImportance.NORMAL, "Daily activity");
        }

        assertTrue(events.getDay(1).isEmpty());
        var highlights = events.getHighlights(1);
        assertEquals(6, highlights.size());
        assertEquals("First warning", highlights.getFirst().description());
        assertTrue(highlights.stream().anyMatch(event -> event.description().equals("Major loss")));
        assertEquals("Warning 49", highlights.getLast().description());
        assertTrue(events.getHighlights(2).isEmpty());
    }
}
