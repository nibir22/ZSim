package com.zsim.core.components;

import java.util.HashMap;
import java.util.Map;

public final class ShelterSeekingComponent
        implements Component {

    private Long targetBuildingId;

    private long nextDecisionTime;

    private final Map<Long, Long> rejectedBuildings =
            new HashMap<>();

    public Long getTargetBuildingId() {
        return targetBuildingId;
    }

    public boolean hasTarget() {
        return targetBuildingId != null;
    }

    public long getNextDecisionTime() {
        return nextDecisionTime;
    }

    public void begin(long buildingId, long time) {

        targetBuildingId = buildingId;
        nextDecisionTime = time;
    }

    public void reject(long buildingId, long retryAfter) {

        rejectedBuildings.put(
                buildingId, retryAfter
        );

        targetBuildingId = null;
    }

    public boolean canConsider(long buildingId, long time) {

        return time >= rejectedBuildings.getOrDefault(
                buildingId, 0L
        );
    }

    public void forgetExpired(long time) {

        rejectedBuildings.entrySet().removeIf(
                entry -> entry.getValue() <= time
        );
    }

    public void defer(long time) {

        targetBuildingId = null;
        nextDecisionTime = time;
    }

    public void clear() {

        targetBuildingId = null;
        nextDecisionTime = 0;
    }
}
