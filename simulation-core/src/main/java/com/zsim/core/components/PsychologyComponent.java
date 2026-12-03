package com.zsim.core.components;

public final class PsychologyComponent implements Component {

    private double nerve;
    private double panic;
    private double stress;
    private double nerveExperience;

    private int survivedEncounters;
    private long freezeUntil;

    private long encounterStartedAt = -1;
    private long lastDangerAt = -1;

    private long lastSuccessfulEncounter = -3600;

    public PsychologyComponent(double nerve) {

        this.nerve = clamp(nerve, 1, 10);
    }

    public double getNerve() {
        return nerve;
    }

    public double getPanic() {
        return panic;
    }

    public double getStress() {
        return stress;
    }

    public double getNerveExperience() {
        return nerveExperience;
    }

    public int getSurvivedEncounters() {
        return survivedEncounters;
    }

    public long getFreezeUntil() {
        return freezeUntil;
    }

    public boolean isFrozen(long time) {

        return time < freezeUntil;
    }

    public void freeze(long time, long duration) {

        freezeUntil = Math.max(
                freezeUntil, time + duration
        );
    }

    public void changePanic(double amount) {

        panic = clamp(panic + amount, 0, 100);
    }

    public void changeStress(double amount) {

        stress = clamp(stress + amount, 0, 100);
    }

    public boolean hasActiveEncounter() {

        return encounterStartedAt >= 0;
    }

    public void observeDanger(long time) {

        if (!hasActiveEncounter()) {

            encounterStartedAt = time;
        }

        lastDangerAt = time;
    }

    public long getEncounterStartedAt() {

        return encounterStartedAt;
    }

    public long getLastDangerAt() {

        return lastDangerAt;
    }

    public boolean completeEncounter(long time) {

        if (!hasActiveEncounter()) {
            return false;
        }

        long duration =
                lastDangerAt - encounterStartedAt;

        encounterStartedAt = -1;
        lastDangerAt = -1;

        if (duration < 10
                || time - lastSuccessfulEncounter < 300) {

            return false;
        }

        lastSuccessfulEncounter = time;

        survivedEncounters++;

        return true;
    }

    public void gainNerveExperience(double amount) {

        if (nerve >= 10 || amount <= 0) {
            return;
        }

        nerveExperience += amount;

        while (nerveExperience >= 100 && nerve < 10) {

            nerveExperience -= 100;

            nerve = Math.min(10, nerve + 0.25);
        }

        if (nerve >= 10) {

            nerveExperience = 0;
        }
    }

    private static double clamp(
            double value,
            double minimum,
            double maximum
    ) {

        return Math.max(
                minimum, Math.min(maximum, value)
        );
    }
}
