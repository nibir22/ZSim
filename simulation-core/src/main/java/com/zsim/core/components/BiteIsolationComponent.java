package com.zsim.core.components;

public final class BiteIsolationComponent implements Component {

    public static final long PRECAUTION_SECONDS = 5 * 3600;

    private long observedBite;
    private PositionComponent destination;
    private long retryAt;

    public BiteIsolationComponent(long observedBite) {
        this.observedBite = observedBite;
    }

    public void observeBite(long time) {
        if (time > observedBite) {
            observedBite = time;
        }
    }

    public boolean isPrecautionActive(long time) {
        return time - observedBite < PRECAUTION_SECONDS;
    }

    public boolean canAttempt(long time) {
        return time >= retryAt && isPrecautionActive(time);
    }

    public void defer(long time) {
        retryAt = time + 600;
        destination = null;
    }

    public PositionComponent getDestination() {
        return destination;
    }

    public void setDestination(PositionComponent destination) {
        this.destination = destination;
    }
}
