package com.zsim.core.components;

import com.zsim.core.infrastructure.InfrastructureConfig;
import com.zsim.core.resources.ResourceType;

public final class BuildingPowerComponent implements Component {

    private long lastUpdate = -1;
    private long remainingRuntime;
    private int fuelLoads;
    private boolean operating;
    private boolean requested;

    public boolean isOperating() {
        return operating;
    }

    public boolean needsService() {
        return remainingRuntime == 0 && fuelLoads >= InfrastructureConfig.GENERATOR_LOADS_BEFORE_SERVICE;
    }

    public ResourceType requestedResource() {
        if (!requested || operating) {
            return null;
        }
        return needsService() ? ResourceType.SPARE_PARTS : ResourceType.DIESEL;
    }

    public void update(long time, boolean requested, boolean canService, InventoryComponent stock) {
        if (operating) {
            remainingRuntime = Math.max(0, remainingRuntime - (time - lastUpdate));
        }
        lastUpdate = time;
        this.requested = requested;
        operating = false;
        if (!requested || stock == null) {
            return;
        }

        if (needsService() && canService && stock.remove(ResourceType.SPARE_PARTS, 1) == 1) {
            fuelLoads = 0;
        }
        if (remainingRuntime == 0 && !needsService() && stock.remove(ResourceType.DIESEL, 1) == 1) {
            remainingRuntime = InfrastructureConfig.GENERATOR_RUNTIME_PER_LOAD;
            fuelLoads++;
        }
        operating = remainingRuntime > 0;
    }
}
