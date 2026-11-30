
package com.zsim.core.components;

public final class StructuralIntegrityComponent
        implements Component {

    private double integrity;

    public StructuralIntegrityComponent(double integrity) {
        if (!Double.isFinite(integrity)
                || integrity < 0 || integrity > 100) {
            throw new IllegalArgumentException(
                    "Integrity must be between 0 and 100."
            );
        }

        this.integrity = integrity;
    }

    public double getIntegrity() {
        return integrity;
    }

    public void damage(double amount) {
        validateAmount(amount);
        integrity = Math.max(0, integrity - amount);
    }

    public void repair(double amount) {
        validateAmount(amount);
        integrity = Math.min(100, integrity + amount);
    }

    public boolean isDestroyed() {
        return integrity <= 0;
    }

    private void validateAmount(double amount) {
        if (!Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException(
                    "Amount must be finite and non-negative."
            );
        }
    }
}
