package com.zsim.core.components;

public final class BuildingConditionComponent
        implements Component {

    private boolean fireDamaged;
    private boolean previouslyLooted;

    public boolean isFireDamaged() {
        return fireDamaged;
    }

    public void setFireDamaged(boolean fireDamaged) {
        this.fireDamaged = fireDamaged;
    }

    public boolean isPreviouslyLooted() {
        return previouslyLooted;
    }

    public void setPreviouslyLooted(boolean previouslyLooted) {
        this.previouslyLooted = previouslyLooted;
    }
}
