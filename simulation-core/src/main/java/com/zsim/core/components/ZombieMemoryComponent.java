package com.zsim.core.components;

public final class ZombieMemoryComponent
        implements Component {

    private boolean hasMemory;

    private double lastKnownX;
    private double lastKnownY;

    private long observedTime;
    private long searchUntil;
    private long nextSearchTime;

    private int searchAttempts;

    public boolean hasMemory() {
        return hasMemory;
    }

    public double getLastKnownX() {
        return lastKnownX;
    }

    public double getLastKnownY() {
        return lastKnownY;
    }

    public long getObservedTime() {
        return observedTime;
    }

    public long getSearchUntil() {
        return searchUntil;
    }

    public long getNextSearchTime() {
        return nextSearchTime;
    }

    public int getSearchAttempts() {
        return searchAttempts;
    }

    public void remember(
            double x,
            double y,
            long time
    ) {

        hasMemory = true;

        lastKnownX = x;
        lastKnownY = y;

        observedTime = time;

        searchUntil = 0;
        nextSearchTime = 0;
        searchAttempts = 0;
    }

    public void beginSearch(
            long time,
            long duration
    ) {

        searchUntil = time + duration;
        nextSearchTime = time;

        searchAttempts = 0;
    }

    public void recordSearchAttempt(
            long nextSearchTime
    ) {

        searchAttempts++;

        this.nextSearchTime = nextSearchTime;
    }

    public boolean isSearching(long time) {

        return hasMemory
                && searchUntil > time;
    }

    public void clear() {

        hasMemory = false;

        lastKnownX = 0;
        lastKnownY = 0;

        observedTime = 0;
        searchUntil = 0;
        nextSearchTime = 0;

        searchAttempts = 0;
    }
}
