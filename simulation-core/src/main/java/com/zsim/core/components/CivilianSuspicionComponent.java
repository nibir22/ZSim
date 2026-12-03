package com.zsim.core.components;

public final class CivilianSuspicionComponent
        implements Component {

    private Long observedEntityId;

    private long firstObservedTime;

    private long lastObservedTime;

    private double suspicion;

    private boolean observing;

    public Long getObservedEntityId() {
        return observedEntityId;
    }

    public long getFirstObservedTime() {
        return firstObservedTime;
    }

    public long getLastObservedTime() {
        return lastObservedTime;
    }

    public double getSuspicion() {
        return suspicion;
    }

    public boolean isObserving() {
        return observing;
    }

    public void observe(
            long entityId,
            long time,
            double increase
    ) {

        if (observedEntityId == null
                || observedEntityId != entityId) {

            observedEntityId = entityId;

            firstObservedTime = time;
        }

        lastObservedTime = time;

        suspicion = Math.min(
                100,
                suspicion + increase
        );
    }

    public void setObserving(boolean observing) {

        this.observing = observing;
    }

    public void decay(double amount) {

        suspicion = Math.max(
                0,
                suspicion - amount
        );

        observing = false;

        if (suspicion == 0) {

            observedEntityId = null;
        }
    }

    public void clear() {

        observedEntityId = null;

        suspicion = 0;
        observing = false;

        firstObservedTime = 0;
        lastObservedTime = 0;
    }
}
