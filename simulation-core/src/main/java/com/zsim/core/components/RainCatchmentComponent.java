package com.zsim.core.components;

import com.zsim.core.resources.ResourceType;
import com.zsim.core.time.SimulationClock;

public final class RainCatchmentComponent implements Component {

    private static final int CAPACITY = 48;
    private static final int TREATMENT_BATCH = 8;
    private static final int MINIMUM_BATCH = 4;

    private int untreatedWater;
    private boolean treatmentEnabled;
    private long nextTreatmentTime;

    public int getUntreatedWater() {
        return untreatedWater;
    }

    public void collect(int amount) {
        untreatedWater += Math.max(0, Math.min(amount, CAPACITY - untreatedWater));
    }

    public void setTreatmentEnabled(boolean enabled) {
        treatmentEnabled = enabled;
    }

    public boolean hasWaterToTreat() {
        return treatmentEnabled && untreatedWater >= MINIMUM_BATCH;
    }

    public int treat(long time, InventoryComponent storage, InventoryComponent personal) {
        if (!hasWaterToTreat() || time < nextTreatmentTime) {
            return 0;
        }
        if (storage.remove(ResourceType.DISINFECTANT, 1) == 0
                && (personal == null || personal.remove(ResourceType.DISINFECTANT, 1) == 0)) {
            return 0;
        }

        int amount = Math.min(untreatedWater, TREATMENT_BATCH);
        untreatedWater -= amount;
        storage.add(ResourceType.WATER, amount);
        nextTreatmentTime = time + SimulationClock.SECONDS_PER_HOUR;
        return amount;
    }
}
