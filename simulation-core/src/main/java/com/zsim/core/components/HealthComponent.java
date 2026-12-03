package com.zsim.core.components;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class HealthComponent implements Component {

    public enum WoundType {
        BITE,
        TRAUMA
    }

    public enum WoundStatus {
        OPEN, DISINFECTED, COMPLICATION, RECOVERED
    }

    public record Wound(
            WoundType type, long time, long sourceId, double damage, long treatedAt, WoundStatus status
    ) {
        public Wound(WoundType type, long time, long sourceId, double damage) {
            this(type, time, sourceId, damage, -1);
        }

        public Wound(WoundType type, long time, long sourceId, double damage, long treatedAt) {
            this(type, time, sourceId, damage, treatedAt, WoundStatus.OPEN);
        }

        public boolean isTreated() {
            return treatedAt >= 0;
        }

        private boolean atRisk() {
            return status == WoundStatus.OPEN && damage >= COMPLICATION_WOUND_DAMAGE;
        }

        private Wound withStatus(WoundStatus next) {
            return new Wound(type, time, sourceId, damage, treatedAt, next);
        }
    }

    // Game balance values for the minute-based simulation.
    private static final double COMPLICATION_WOUND_DAMAGE = 18;
    private static final long OPEN_WOUND_DELAY = 6 * 3600;
    private static final long BANDAGED_WOUND_DELAY = 24 * 3600;
    private static final double COMPLICATION_DAMAGE = 0.045;
    private static final long PAIN_RELIEF_DURATION = 90 * 60;

    private List<Wound> wounds;

    private double health = 100;
    private boolean infected = false;
    private long painReliefUntil;

    public double getHealth() {
        return health;
    }

    public void damage(double amount) {
        if (!Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException("Invalid damage.");
        }

        health = Math.max(0, health - amount);
    }

    public void applyWound(WoundType type, long time, long sourceId, double amount) {
        Objects.requireNonNull(type);
        double previousHealth = health;
        damage(amount);

        if (previousHealth > health) {
            if (wounds == null) {
                wounds = new ArrayList<>();
            }
            wounds.add(new Wound(type, time, sourceId, previousHealth - health));
        }
    }

    public List<Wound> getWounds() {
        return wounds == null ? List.of() : List.copyOf(wounds);
    }

    public boolean hasUntreatedWound() {
        return wounds != null && wounds.stream().anyMatch(wound -> !wound.isTreated());
    }

    public boolean hasUntreatedTrauma() {
        return wounds != null && wounds.stream()
                .anyMatch(wound -> wound.type() == WoundType.TRAUMA && !wound.isTreated());
    }

    public boolean treatTrauma(long time, double recoveryFraction) {
        return treatWound(time, recoveryFraction, WoundType.TRAUMA);
    }

    public boolean treatWound(long time, double recoveryFraction) {
        return treatWound(time, recoveryFraction, null);
    }

    private boolean treatWound(long time, double recoveryFraction, WoundType type) {
        if (time < 0 || !Double.isFinite(recoveryFraction)
                || recoveryFraction < 0 || recoveryFraction > 1) {
            throw new IllegalArgumentException("Invalid wound treatment.");
        }

        if (!isAlive() || wounds == null) {
            return false;
        }

        int selected = -1;
        double largestDamage = 0;
        for (int i = 0; i < wounds.size(); i++) {
            Wound wound = wounds.get(i);
            if ((type == null || wound.type() == type) && !wound.isTreated() && wound.damage() > largestDamage) {
                selected = i;
                largestDamage = wound.damage();
            }
        }

        if (selected < 0) {
            return false;
        }

        Wound wound = wounds.get(selected);
        wounds.set(selected, new Wound(wound.type(), wound.time(), wound.sourceId(), wound.damage(), time, wound.status()));
        health = Math.min(100, health + wound.damage() * recoveryFraction);
        return true;
    }

    public boolean hasWoundAtRisk() {
        return wounds != null && wounds.stream().anyMatch(Wound::atRisk);
    }

    public boolean hasWoundComplication() {
        return wounds != null && wounds.stream().anyMatch(wound -> wound.status() == WoundStatus.COMPLICATION);
    }

    public boolean disinfectWound() {
        return changeWoundStatus(Wound::atRisk, WoundStatus.DISINFECTED);
    }

    public boolean treatWoundComplication() {
        return changeWoundStatus(wound -> wound.status() == WoundStatus.COMPLICATION, WoundStatus.RECOVERED);
    }

    private boolean changeWoundStatus(java.util.function.Predicate<Wound> eligible, WoundStatus status) {
        if (!isAlive() || wounds == null) {
            return false;
        }
        int selected = -1;
        double mostSevere = 0;
        for (int i = 0; i < wounds.size(); i++) {
            Wound wound = wounds.get(i);
            if (eligible.test(wound) && wound.damage() > mostSevere) {
                selected = i;
                mostSevere = wound.damage();
            }
        }
        if (selected < 0) {
            return false;
        }
        wounds.set(selected, wounds.get(selected).withStatus(status));
        return true;
    }

    public boolean hasPainRelief(long time) {
        return time < painReliefUntil;
    }

    public boolean canRelievePain(long time) {
        return isAlive() && health <= 85 && wounds != null && !hasPainRelief(time);
    }

    public boolean applyPainRelief(long time) {
        if (!canRelievePain(time)) {
            return false;
        }
        painReliefUntil = time + PAIN_RELIEF_DURATION;
        return true;
    }

    public void advanceWounds(long simulationTime) {
        if (!isAlive() || wounds == null) {
            return;
        }

        double damage = 0;
        for (int index = 0; index < wounds.size(); index++) {
            Wound wound = wounds.get(index);
            long delay = wound.isTreated() ? BANDAGED_WOUND_DELAY : OPEN_WOUND_DELAY;
            if (wound.atRisk() && simulationTime - wound.time() >= delay) {
                wound = wound.withStatus(WoundStatus.COMPLICATION);
                wounds.set(index, wound);
            }
            if (wound.status() == WoundStatus.COMPLICATION) {
                damage += COMPLICATION_DAMAGE;
            }
        }
        if (damage > 0) {
            damage(damage);
        }
    }

    public boolean isAlive() {
        return health > 0;
    }

    public boolean isInfected() {
        return infected;
    }

    public void setInfected(boolean infected) {
        this.infected = infected;
    }
}
