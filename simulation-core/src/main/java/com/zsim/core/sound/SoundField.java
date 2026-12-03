package com.zsim.core.sound;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class SoundField {

    private static final double CELL_SIZE = 80;

    private final Map<Long, List<SoundEvent>> localSounds =
            new HashMap<>();

    private final List<SoundEvent> loudSounds =
            new ArrayList<>();

    public void clear() {

        localSounds.clear();
        loudSounds.clear();
    }

    public void add(SoundEvent event) {

        // Long-range sounds are handled separately.
        // Ordinary footsteps use local spatial cells.
        if (event.type().getRadius() > CELL_SIZE) {

            loudSounds.add(event);

            return;
        }

        long key = key(
                cell(event.x()),
                cell(event.y())
        );

        localSounds.computeIfAbsent(
                key,
                ignored -> new ArrayList<>()
        ).add(event);
    }

    public SoundEvent findStrongest(
            double x,
            double y,
            long time
    ) {

        return findStrongest(x, y, time, event -> true);
    }

    public SoundEvent findStrongest(double x, double y, long time, Predicate<SoundEvent> audible) {
        if (localSounds.isEmpty() && loudSounds.isEmpty()) {
            return null;
        }

        SoundEvent best = null;

        int cx = cell(x);
        int cy = cell(y);

        for (int dy = -1; dy <= 1; dy++) {

            for (int dx = -1; dx <= 1; dx++) {

                List<SoundEvent> sounds =
                        localSounds.get(
                                key(cx + dx, cy + dy)
                        );

                if (sounds == null) {
                    continue;
                }

                for (SoundEvent event : sounds) {

                    if (!audible.test(event)) {
                        continue;
                    }
                    best = stronger(
                            best, event, x, y, time
                    );
                }
            }
        }

        for (SoundEvent event : loudSounds) {

            if (!audible.test(event)) {
                continue;
            }

            best = stronger(
                    best, event, x, y, time
            );
        }

        return best;
    }

    private SoundEvent stronger(
            SoundEvent current,
            SoundEvent candidate,
            double x,
            double y,
            long time
    ) {

        if (!candidate.isActive(time)) {
            return current;
        }

        double strength =
                candidate.strengthAt(x, y);

        if (strength <= 0) {
            return current;
        }

        if (current == null) {
            return candidate;
        }

        double previousStrength =
                current.strengthAt(x, y);

        if (strength > previousStrength) {
            return candidate;
        }

        if (strength == previousStrength
                && candidate.sourceId()
                < current.sourceId()) {

            return candidate;
        }

        return current;
    }

    private int cell(double coordinate) {

        return (int) Math.floor(
                coordinate / CELL_SIZE
        );
    }

    private long key(int x, int y) {

        return ((long) x << 32)
                | (y & 0xffffffffL);
    }
}
