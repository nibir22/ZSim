package com.zsim.core.components;

import com.zsim.core.world.definitions.EvacuationExit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FamilySearchComponent implements Component {

    public record Lead(long relativeId, PositionComponent position, double affinity) {
    }

    public record Journey(
            long relativeId, PositionComponent destination, long shelterId, long seenAt, double affinity,
            EvacuationExit exit
    ) {
    }

    private static final long RECENT_SIGHTING = 900;
    private static final long SEPARATION_TIME = 3 * 3600;
    private static final long RETRY_INTERVAL = 6 * 3600;
    private static final long RADIO_REQUEST_INTERVAL = 2 * 3600;

    static final class Relative {
        final List<PositionComponent> familiarPlaces;
        final Map<PositionComponent, Long> checkedUntil = new HashMap<>();
        PositionComponent lastSeen;
        PositionComponent radioLead;
        long radioLeadAt = -1;
        long seenAt;
        boolean knownDead;
        boolean separated;

        Relative(List<PositionComponent> familiarPlaces) {
            this.familiarPlaces = List.copyOf(familiarPlaces);
        }
    }

    private final Map<Long, Relative> relatives = new HashMap<>();
    private Lead lead;
    private Journey journey;
    private long nextRadioRequest;

    public void rememberPlaces(long id, List<PositionComponent> places) {
        relatives.putIfAbsent(id, new Relative(places));
    }

    public boolean knows(long id) {
        return relatives.containsKey(id);
    }

    public boolean observe(long id, PositionComponent position, long time, boolean alive) {
        Relative relative = relatives.get(id);
        if (!position.equals(relative.lastSeen)) {
            relative.checkedUntil.remove(relative.lastSeen);
        }
        boolean reunited = relative.separated && alive && !relative.knownDead;
        relative.separated = false;
        relative.lastSeen = position;
        relative.seenAt = time;
        relative.knownDead = !alive;
        return reunited;
    }

    public boolean markSeparated(long id, long time) {
        Relative relative = relatives.get(id);
        if (relative.separated || relative.knownDead || relative.lastSeen == null
                || time - relative.seenAt < SEPARATION_TIME) {
            return false;
        }
        relative.separated = true;
        return true;
    }

    public List<PositionComponent> leads(long id, long time) {
        Relative relative = relatives.get(id);
        if (relative.knownDead
                || relative.lastSeen != null && time - relative.seenAt < RECENT_SIGHTING) {
            return List.of();
        }

        List<PositionComponent> places = new ArrayList<>();
        if (relative.radioLead != null && time - relative.radioLeadAt < RETRY_INTERVAL
                && (relative.lastSeen == null || relative.radioLeadAt > relative.seenAt)) {
            places.add(relative.radioLead);
        }
        if (relative.lastSeen != null) {
            places.add(relative.lastSeen);
        }
        places.addAll(relative.familiarPlaces);
        return places.stream().distinct()
                .filter(place -> relative.checkedUntil.getOrDefault(place, 0L) <= time)
                .toList();
    }

    public boolean canRequestByRadio(long time) {
        return lead != null && time >= nextRadioRequest;
    }

    public void requestedByRadio(long time) {
        nextRadioRequest = time + RADIO_REQUEST_INTERVAL;
    }

    public boolean recordRadioLead(long relativeId, PositionComponent position, long time) {
        Relative relative = relatives.get(relativeId);
        if (relative == null || relative.knownDead || relative.radioLeadAt >= time
                || relative.lastSeen != null && relative.seenAt >= time) {
            return false;
        }
        relative.radioLead = position;
        relative.radioLeadAt = time;
        relative.checkedUntil.remove(position);
        return true;
    }

    public void checked(Lead checked, long time) {
        relatives.get(checked.relativeId()).checkedUntil
                .put(checked.position(), time + RETRY_INTERVAL);
    }

    public Journey getJourney() {
        return journey;
    }

    public void setJourney(Journey journey) {
        this.journey = journey;
    }

    public Lead getLead() {
        return lead;
    }

    public void setLead(Lead lead) {
        this.lead = lead;
    }
}
