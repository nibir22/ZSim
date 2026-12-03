package com.zsim.core.components;

import com.zsim.core.stamina.StaminaConfig;

public final class StaminaComponent implements Component {

    private double stamina = StaminaConfig.MAX_STAMINA;

    private boolean exhausted;

    public double getStamina() {
        return stamina;
    }

    public double getFraction() {

        return stamina / StaminaConfig.MAX_STAMINA;
    }

    public boolean isExhausted() {
        return exhausted;
    }

    public boolean canSprint() {
        return !exhausted;
    }

    public void consume(double amount) {

        validate(amount);

        stamina = Math.max(0, stamina - amount);

        if (stamina <= StaminaConfig.EXHAUSTION_THRESHOLD) {

            exhausted = true;
        }
    }

    public void recover(double amount) {

        validate(amount);

        stamina = Math.min(
                StaminaConfig.MAX_STAMINA,
                stamina + amount
        );

        if (stamina >=
                StaminaConfig.SPRINT_RESUME_THRESHOLD) {

            exhausted = false;
        }
    }

    private void validate(double amount) {

        if (!Double.isFinite(amount) || amount < 0) {

            throw new IllegalArgumentException(
                    "Invalid stamina amount."
            );
        }
    }
}
