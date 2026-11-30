package com.zsim.core.time;

public final class SimulationClock {

    public static final long SECONDS_PER_MINUTE = 60;
    public static final long SECONDS_PER_HOUR = 3600;
    public static final long SECONDS_PER_DAY = 86400;

    private long elapsedSeconds;

    public SimulationClock() {
        this.elapsedSeconds = 0;
    }

    public void advance(long seconds) {
        if (seconds < 0) {
            throw new IllegalArgumentException(
                    "Simulation time cannot move backwards."
            );
        }

        elapsedSeconds = Math.addExact(elapsedSeconds, seconds);
    }

    public long getElapsedSeconds() {
        return elapsedSeconds;
    }

    public long getDay() {
        return elapsedSeconds / SECONDS_PER_DAY + 1;
    }

    public int getHour() {
        return (int) ((elapsedSeconds / SECONDS_PER_HOUR) % 24);
    }

    public int getMinute() {
        return (int) ((elapsedSeconds / SECONDS_PER_MINUTE) % 60);
    }

    public int getSecond() {
        return (int) (elapsedSeconds % 60);
    }

    public String getFormattedTime() {
        return String.format(
                "Day %d - %02d:%02d:%02d",
                getDay(),
                getHour(),
                getMinute(),
                getSecond()
        );
    }

    public void reset() {
        elapsedSeconds = 0;
    }
}