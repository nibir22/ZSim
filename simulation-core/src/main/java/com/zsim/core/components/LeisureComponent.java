package com.zsim.core.components;

public final class LeisureComponent implements Component {

    public enum Choice {
        REST_AT_HOME,
        EXPLORE
    }

    private Choice choice = Choice.REST_AT_HOME;

    private long nextDecisionTime = 0;

    private double targetX;
    private double targetY;

    public Choice getChoice() {
        return choice;
    }

    public long getNextDecisionTime() {
        return nextDecisionTime;
    }

    public double getTargetX() {
        return targetX;
    }

    public double getTargetY() {
        return targetY;
    }

    public void restAtHome(long until) {

        choice = Choice.REST_AT_HOME;
        nextDecisionTime = until;
    }

    public void explore(
            double x,
            double y,
            long until
    ) {

        choice = Choice.EXPLORE;

        targetX = x;
        targetY = y;

        nextDecisionTime = until;
    }

    public void reset() {

        choice = Choice.REST_AT_HOME;
        nextDecisionTime = 0;
    }
}
