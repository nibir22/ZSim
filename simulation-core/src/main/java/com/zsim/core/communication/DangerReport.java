package com.zsim.core.communication;

public record DangerReport(
        long originalSourceId,
        long observedTime,
        Double dangerX,
        Double dangerY,
        double credibility,
        int relayCount
) {

    public DangerReport relay(double credibility) {

        return new DangerReport(
                originalSourceId,
                observedTime,
                dangerX,
                dangerY,
                credibility,
                relayCount + 1
        );
    }

    public boolean hasLocation() {

        return dangerX != null && dangerY != null;
    }
}
