package com.zsim.core.components;

public final class CombatComponent implements Component {

    private Long targetId;

    private long nextAttackTime;

    private boolean fighting;

    private double fightUtility;
    private double fleeUtility;

    private int attacks;
    private int kills;

    public Long getTargetId() {
        return targetId;
    }

    public boolean isFighting() {
        return fighting;
    }

    public long getNextAttackTime() {
        return nextAttackTime;
    }

    public double getFightUtility() {
        return fightUtility;
    }

    public double getFleeUtility() {
        return fleeUtility;
    }

    public int getAttacks() {
        return attacks;
    }

    public int getKills() {
        return kills;
    }

    public void beginCombat(long targetId) {

        this.targetId = targetId;
        fighting = true;
    }

    public void setUtilities(
            double fight,
            double flee
    ) {

        fightUtility = fight;
        fleeUtility = flee;
    }

    public void recordAttack(long nextAttackTime) {

        attacks++;
        this.nextAttackTime = nextAttackTime;
    }

    public void recordKill() {
        kills++;
    }

    public void disengage() {

        targetId = null;
        fighting = false;
    }
}
