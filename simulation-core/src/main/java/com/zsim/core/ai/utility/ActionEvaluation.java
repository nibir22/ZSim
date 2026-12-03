package com.zsim.core.ai.utility;

public record ActionEvaluation(
        SurvivorAction action,
        double utility,
        boolean available,
        String reason
) {

    public ActionEvaluation {

        utility = Math.max(
                0, Math.min(100, utility)
        );
    }

    public static ActionEvaluation available(
            SurvivorAction action,
            double utility,
            String reason
    ) {

        return new ActionEvaluation(
                action,
                utility,
                true,
                reason
        );
    }

    public static ActionEvaluation unavailable(
            SurvivorAction action,
            String reason
    ) {

        return new ActionEvaluation(
                action,
                0,
                false,
                reason
        );
    }
}
