package com.zsim.core.components;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

public final class ResidenceComponent implements Component {

    public record ResidenceEvent(
            long simulationTime,
            Long previousBuildingId,
            Long newBuildingId,
            String reason
    ) {
    }

    private final long originalBuildingId;

    private Long currentBuildingId;
    private Long temporaryShelterId;

    private final List<ResidenceEvent> history =
            new ArrayList<>();

    public ResidenceComponent(long buildingId) {

        this.originalBuildingId = buildingId;
        this.currentBuildingId = buildingId;
    }

    public long getOriginalBuildingId() {
        return originalBuildingId;
    }

    public OptionalLong getCurrentBuildingId() {

        return currentBuildingId == null
                ? OptionalLong.empty()
                : OptionalLong.of(currentBuildingId);
    }

    public OptionalLong getTemporaryShelterId() {

        return temporaryShelterId == null
                ? OptionalLong.empty()
                : OptionalLong.of(temporaryShelterId);
    }

    public OptionalLong getPreferredShelterId() {

        if (temporaryShelterId != null) {
            return OptionalLong.of(temporaryShelterId);
        }

        return getCurrentBuildingId();
    }

    // Compatibility with our existing population tests.
    // New systems should use getCurrentBuildingId().
    public long buildingId() {

        return getCurrentBuildingId()
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Agent has no current residence."
                        ));
    }

    public boolean hasResidence() {
        return currentBuildingId != null;
    }

    public boolean hasTemporaryShelter() {
        return temporaryShelterId != null;
    }

    public void changeResidence(
            Long newBuildingId,
            long simulationTime,
            String reason
    ) {

        if (java.util.Objects.equals(
                currentBuildingId, newBuildingId
        )) {
            return;
        }

        history.add(new ResidenceEvent(
                simulationTime,
                currentBuildingId,
                newBuildingId,
                reason
        ));

        currentBuildingId = newBuildingId;
    }

    public void changeTemporaryShelter(
            Long newBuildingId
    ) {

        temporaryShelterId = newBuildingId;
    }

    public List<ResidenceEvent> getHistory() {
        return List.copyOf(history);
    }
}
