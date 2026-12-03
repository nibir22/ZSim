package com.zsim.core.components;

import com.zsim.core.social.TrustEventType;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TrustComponent implements Component {

    public record TrustEvent(
            long time,
            long targetId,
            TrustEventType type,
            double previousTrust,
            double newTrust,
            String reason
    ) {
    }

    public static final class TrustRecord {

        private final long targetId;
        private final double initialTrust;

        private double trust;

        private int positiveInteractions;
        private int negativeInteractions;

        private long lastInteraction = -1;

        private TrustRecord(
                long targetId,
                double initialTrust
        ) {

            this.targetId = targetId;

            this.initialTrust = clamp(initialTrust);

            this.trust = this.initialTrust;
        }

        public long getTargetId() {
            return targetId;
        }

        public double getTrust() {
            return trust;
        }

        public double getInitialTrust() {
            return initialTrust;
        }

        public int getPositiveInteractions() {
            return positiveInteractions;
        }

        public int getNegativeInteractions() {
            return negativeInteractions;
        }

        public long getLastInteraction() {
            return lastInteraction;
        }
    }

    private static final int MAX_HISTORY = 200;

    private final Map<Long, TrustRecord> records =
            new HashMap<>();

    private final ArrayDeque<TrustEvent> history =
            new ArrayDeque<>();

    public TrustRecord initialize(
            long targetId,
            double initialTrust
    ) {

        return records.computeIfAbsent(
                targetId,
                id -> new TrustRecord(id, initialTrust)
        );
    }

    public boolean knows(long targetId) {

        return records.containsKey(targetId);
    }

    public TrustRecord getRecord(long targetId) {

        return records.get(targetId);
    }

    public double getTrust(
            long targetId,
            double fallback
    ) {

        TrustRecord record = records.get(targetId);

        return record == null
                ? fallback
                : record.getTrust();
    }

    public TrustEvent change(
            long targetId,
            double initialTrust,
            double amount,
            TrustEventType type,
            long time,
            String reason
    ) {

        TrustRecord record = initialize(
                targetId, initialTrust
        );

        double previous = record.trust;

        record.trust = clamp(
                record.trust + amount
        );

        if (amount > 0) {

            record.positiveInteractions++;

        } else if (amount < 0) {

            record.negativeInteractions++;
        }

        record.lastInteraction = time;

        TrustEvent event = new TrustEvent(
                time,
                targetId,
                type,
                previous,
                record.trust,
                reason
        );

        history.addFirst(event);

        while (history.size() > MAX_HISTORY) {

            history.removeLast();
        }

        return event;
    }

    public Map<Long, TrustRecord> getRecords() {

        return Map.copyOf(records);
    }

    public List<TrustEvent> getHistory() {

        return List.copyOf(history);
    }

    private static double clamp(double value) {

        return Math.max(
                1, Math.min(10, value)
        );
    }
}
