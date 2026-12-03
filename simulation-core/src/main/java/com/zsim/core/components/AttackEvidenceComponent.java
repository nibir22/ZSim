package com.zsim.core.components;

public record AttackEvidenceComponent(
        long victimId,
        double attackerX,
        double attackerY,
        double victimX,
        double victimY,
        long simulationTime
) implements Component {
}
