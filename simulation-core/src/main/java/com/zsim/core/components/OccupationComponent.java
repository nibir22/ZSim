package com.zsim.core.components;

import com.zsim.core.occupation.OccupationType;

import java.util.Objects;
import java.util.OptionalLong;

public final class OccupationComponent implements Component {

    private final OccupationType originalOccupation;

    private OccupationType occupation;
    private Long workplaceId;

    public OccupationComponent(
            OccupationType occupation,
            Long workplaceId
    ) {

        this.originalOccupation =
                Objects.requireNonNull(occupation);

        this.occupation = occupation;
        this.workplaceId = workplaceId;
    }

    public OccupationType getOriginalOccupation() {
        return originalOccupation;
    }

    public OccupationType getOccupation() {
        return occupation;
    }

    public OptionalLong getWorkplaceId() {

        return workplaceId == null
                ? OptionalLong.empty()
                : OptionalLong.of(workplaceId);
    }

    public boolean hasWorkplace() {
        return workplaceId != null;
    }

    public void changeOccupation(
            OccupationType occupation,
            Long workplaceId
    ) {

        this.occupation =
                Objects.requireNonNull(occupation);

        this.workplaceId = workplaceId;
    }
}
