
package com.zsim.core.components;

public final class FortificationComponent
        implements Component {

    private boolean barricaded;
    private boolean fenced;

    public FortificationComponent(
            boolean barricaded,
            boolean fenced
    ) {
        this.barricaded = barricaded;
        this.fenced = fenced;
    }

    public boolean isBarricaded() {
        return barricaded;
    }

    public void setBarricaded(boolean barricaded) {
        this.barricaded = barricaded;
    }

    public boolean isFenced() {
        return fenced;
    }

    public void setFenced(boolean fenced) {
        this.fenced = fenced;
    }
}
