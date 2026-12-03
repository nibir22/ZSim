package com.zsim.core.components;

import com.zsim.core.ai.utility.ActionEvaluation;
import com.zsim.core.ai.utility.SurvivorAction;

import java.util.ArrayDeque;
import java.util.List;

public final class DecisionComponent implements Component {

    public record DecisionEvent(
            long time,
            SurvivorAction previous,
            SurvivorAction selected,
            double utility,
            String reason
    ) {
    }

    private static final int MAX_HISTORY = 100;

    private SurvivorAction selectedAction =
            SurvivorAction.IDLE;

    private double selectedUtility;

    private String reason = "No decision yet.";

    private long selectedAt;

    private long committedUntil;

    private List<ActionEvaluation> evaluations =
            List.of();

    private final ArrayDeque<DecisionEvent> history =
            new ArrayDeque<>();

    public void update(
            List<ActionEvaluation> evaluations,
            ActionEvaluation selected,
            long time,
            long commitment
    ) {

        this.evaluations = List.copyOf(evaluations);

        if (selected.action() != selectedAction) {

            history.addFirst(
                    new DecisionEvent(
                            time,
                            selectedAction,
                            selected.action(),
                            selected.utility(),
                            selected.reason()
                    )
            );

            while (history.size() > MAX_HISTORY) {

                history.removeLast();
            }

            selectedAt = time;

            committedUntil = time + commitment;
        }

        selectedAction = selected.action();

        selectedUtility = selected.utility();

        reason = selected.reason();
    }

    public SurvivorAction getSelectedAction() {

        return selectedAction;
    }

    public double getSelectedUtility() {

        return selectedUtility;
    }

    public String getReason() {

        return reason;
    }

    public long getSelectedAt() {

        return selectedAt;
    }

    public long getCommittedUntil() {

        return committedUntil;
    }

    public boolean isCommitted(long time) {

        return time < committedUntil;
    }

    public List<ActionEvaluation> getEvaluations() {

        return evaluations;
    }

    public List<DecisionEvent> getHistory() {

        return List.copyOf(history);
    }
}
