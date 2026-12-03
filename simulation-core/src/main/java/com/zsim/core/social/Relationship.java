package com.zsim.core.social;

import java.util.Objects;

public final class Relationship {

    private final long targetId;
    private final RelationshipType type;

    private double affinity;

    public Relationship(
            long targetId,
            RelationshipType type,
            double affinity
    ) {

        this.targetId = targetId;
        this.type = Objects.requireNonNull(type);

        setAffinity(affinity);
    }

    public long getTargetId() {
        return targetId;
    }

    public RelationshipType getType() {
        return type;
    }

    public double getAffinity() {
        return affinity;
    }

    public void setAffinity(double affinity) {

        if (!Double.isFinite(affinity)
                || affinity < 0
                || affinity > 1) {

            throw new IllegalArgumentException(
                    "Affinity must be between 0 and 1."
            );
        }

        this.affinity = affinity;
    }

    public void modifyAffinity(double amount) {

        if (!Double.isFinite(amount)) {
            throw new IllegalArgumentException(
                    "Invalid affinity change."
            );
        }

        setAffinity(
                Math.max(0, Math.min(1, affinity + amount))
        );
    }
}
