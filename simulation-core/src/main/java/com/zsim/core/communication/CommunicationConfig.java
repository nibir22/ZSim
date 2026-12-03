package com.zsim.core.communication;

public final class CommunicationConfig {

    private CommunicationConfig() {
    }

    public static final double TALK_RADIUS = 12;

    public static final double WARNING_RADIUS = 35;

    public static final long COMMUNICATION_COOLDOWN = 30;

    public static final double DIRECT_CREDIBILITY = 0.95;

    public static final double RELAY_MULTIPLIER = 0.72;

    public static final double MIN_CREDIBILITY = 0.20;

    public static final double BELIEF_THRESHOLD = 0.80;

    public static final int MAX_RELAY_COUNT = 5;

    public static final int MAX_RECIPIENTS = 6;
}
