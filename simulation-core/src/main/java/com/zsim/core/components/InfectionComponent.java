package com.zsim.core.components;

import com.zsim.core.infection.InfectionStage;

import java.util.OptionalLong;

public record InfectionComponent(
        long infectionTime,
        long symptomTime,
        long terminalTime,
        Long sourceId
) implements Component {

    public InfectionComponent {

        if (infectionTime < 0
                || symptomTime <= infectionTime
                || terminalTime <= symptomTime) {

            throw new IllegalArgumentException(
                    "Invalid infection timeline."
            );
        }
    }

    public InfectionStage getStage(long time) {

        if (time >= terminalTime) {
            return InfectionStage.TERMINAL;
        }

        if (time >= symptomTime) {
            return InfectionStage.SYMPTOMATIC;
        }

        return InfectionStage.INCUBATING;
    }

    public OptionalLong getSourceId() {

        return sourceId == null
                ? OptionalLong.empty()
                : OptionalLong.of(sourceId);
    }

    public double getProgress(long time) {

        double progress =
                (double) (time - infectionTime)
                / (terminalTime - infectionTime);

        return Math.max(0, Math.min(1, progress));
    }
}
