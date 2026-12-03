package com.zsim.core.components;

import java.util.ArrayList;
import java.util.List;

public final class ThreatComponent implements Component {

    public static final long MEMORY_DURATION = 6 * 3600L;
    public static final long REFUGE_DURATION = 30 * 60L;

    public static final double DANGER_RADIUS = 60.0;

    private static final int MAX_MEMORIES = 16;

    private static final double MERGE_DISTANCE = 20.0;

    public enum State {
        NORMAL,
        FLEEING,
        TAKING_REFUGE
    }

    public record ThreatMemory(
            double x,
            double y,
            long observedTime
    ) {
    }

    private final List<ThreatMemory> memories =
            new ArrayList<>();

    private State state = State.NORMAL;

    private Long threatId;

    private long lastSeenTime;
    private long nextDecisionTime;
    private long refugeUntil;

    public State getState() {
        return state;
    }

    public Long getThreatId() {
        return threatId;
    }

    public long getLastSeenTime() {
        return lastSeenTime;
    }

    public long getNextDecisionTime() {
        return nextDecisionTime;
    }

    public long getRefugeUntil() {
        return refugeUntil;
    }

    public boolean isFleeing() {

        // Preserve the existing engine's emergency behavior
        // lock for both fleeing and taking refuge.
        return state != State.NORMAL;
    }

    public boolean isActivelyFleeing() {
        return state == State.FLEEING;
    }

    public boolean isTakingRefuge() {
        return state == State.TAKING_REFUGE;
    }

    public void observe(long threatId, long time) {

        this.threatId = threatId;
        this.lastSeenTime = time;

        state = State.FLEEING;
    }

    public void observe(
            long threatId,
            double x,
            double y,
            long time
    ) {

        observe(threatId, time);

        rememberDanger(x, y, time);
    }

    public void rememberDanger(
            double x,
            double y,
            long time
    ) {

        forgetExpired(time);

        for (int i = 0; i < memories.size(); i++) {

            ThreatMemory previous = memories.get(i);

            if (Math.hypot(
                    x - previous.x(),
                    y - previous.y()
            ) <= MERGE_DISTANCE) {

                memories.remove(i);

                memories.add(
                        new ThreatMemory(x, y, time)
                );

                return;
            }
        }

        if (memories.size() >= MAX_MEMORIES) {
            memories.removeFirst();
        }

        memories.add(
                new ThreatMemory(x, y, time)
        );
    }

    public List<ThreatMemory> getMemories() {
        return List.copyOf(memories);
    }

    public void forgetExpired(long time) {

        memories.removeIf(memory ->
                time - memory.observedTime()
                        >= MEMORY_DURATION);
    }

    public boolean isDangerous(
            double x,
            double y,
            long time
    ) {

        return distanceToDanger(x, y, time)
                < DANGER_RADIUS;
    }

    public double distanceToDanger(
            double x,
            double y,
            long time
    ) {

        double nearest = Double.POSITIVE_INFINITY;

        for (ThreatMemory memory : memories) {

            if (time - memory.observedTime()
                    >= MEMORY_DURATION) {
                continue;
            }

            nearest = Math.min(
                    nearest,
                    Math.hypot(
                            x - memory.x(),
                            y - memory.y()
                    )
            );
        }

        return nearest;
    }

    public void beginRefuge(long time) {

        state = State.TAKING_REFUGE;

        threatId = null;

        refugeUntil = time + REFUGE_DURATION;
        nextDecisionTime = time;
    }

    public void setNextDecisionTime(long time) {
        nextDecisionTime = time;
    }

    public void resumeNormal() {

        state = State.NORMAL;

        threatId = null;
        nextDecisionTime = 0;
        refugeUntil = 0;

        // Memories intentionally survive recovery.
    }

    public void clear() {

        resumeNormal();

        memories.clear();

        lastSeenTime = 0;
    }
}
