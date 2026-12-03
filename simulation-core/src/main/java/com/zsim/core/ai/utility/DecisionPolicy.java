package com.zsim.core.ai.utility;

import com.zsim.core.components.DecisionComponent;

import java.util.Comparator;
import java.util.List;

public final class DecisionPolicy {

    private static final double SWITCH_MARGIN = 15;

    private DecisionPolicy() {
    }

    public static ActionEvaluation select(
            List<ActionEvaluation> evaluations,
            DecisionComponent previous,
            long time
    ) {

        ActionEvaluation best = evaluations.stream()
                .filter(ActionEvaluation::available)
                .max(
                        Comparator.comparingDouble(
                                ActionEvaluation::utility
                        )
                )
                .orElse(
                        ActionEvaluation.available(
                                SurvivorAction.IDLE,
                                0,
                                "No feasible action."
                        )
                );

        // Emergencies always interrupt ordinary tasks.

        if (best.action() == SurvivorAction.FLEE
                || best.action() == SurvivorAction.FIGHT) {

            return best;
        }

        if (previous == null
                || !previous.isCommitted(time)) {

            return best;
        }

        ActionEvaluation current = evaluations.stream()
                .filter(ActionEvaluation::available)
                .filter(evaluation ->
                        evaluation.action()
                                == previous.getSelectedAction())
                .findFirst()
                .orElse(null);

        if (current == null) {

            return best;
        }

        if (best.utility()
                >= current.utility() + SWITCH_MARGIN) {

            return best;
        }

        return current;
    }

    public static long commitment(SurvivorAction action) {

        return switch (action) {

            case FLEE, FIGHT -> 0;

            case SCAVENGE,
                 FIND_FAMILY,
                 EVACUATE,
                 ISOLATE,
                 RETURN_HOME,
                 SEEK_SHELTER -> 180;

            case SLEEP -> 300;

            case BARRICADE -> 120;

            case REST -> 60;

            default -> 30;
        };
    }
}
