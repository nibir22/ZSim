package com.zsim.core.sound;

public record SoundEvent(
        long sourceId,
        SoundType type,
        double x,
        double y,
        long createdAt,
        long expiresAt
) {

    public SoundEvent {

        if (type == null
                || !Double.isFinite(x)
                || !Double.isFinite(y)
                || expiresAt <= createdAt) {

            throw new IllegalArgumentException(
                    "Invalid sound event."
            );
        }
    }

    public boolean isActive(long time) {

        return time >= createdAt
                && time < expiresAt;
    }

    public double strengthAt(
            double listenerX,
            double listenerY
    ) {

        double distance = Math.hypot(
                listenerX - x,
                listenerY - y
        );

        return Math.max(
                0,
                1.0 - distance / type.getRadius()
        );
    }
}
