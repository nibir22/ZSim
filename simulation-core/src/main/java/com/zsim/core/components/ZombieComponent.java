package com.zsim.core.components;

import com.zsim.core.zombie.ZombieState;

public final class ZombieComponent implements Component {

    private final long reanimationTime;

    private ZombieState state = ZombieState.DORMANT;

    private Long targetId;

    private long nextAttackTime;
    private long nextDecisionTime;

    public ZombieComponent(long reanimationTime) {
        this.reanimationTime = reanimationTime;
    }

    public long getReanimationTime() {
        return reanimationTime;
    }

    public ZombieState getState() {
        return state;
    }

    public void setState(ZombieState state) {

        if (isActive()) {
            this.state = state;
        }
    }

    public Long getTargetId() {
        return targetId;
    }

    public void setTargetId(Long targetId) {
        this.targetId = targetId;
    }

    public long getNextAttackTime() {
        return nextAttackTime;
    }

    public void setNextAttackTime(long time) {
        nextAttackTime = time;
    }

    public long getNextDecisionTime() {
        return nextDecisionTime;
    }

    public void setNextDecisionTime(long time) {
        nextDecisionTime = time;
    }

    public boolean isActive() {
        return state != ZombieState.DESTROYED;
    }

    public void destroy() {

        state = ZombieState.DESTROYED;
        targetId = null;
    }
}
