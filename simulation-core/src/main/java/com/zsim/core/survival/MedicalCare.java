package com.zsim.core.survival;

import com.zsim.core.components.HealthComponent;
import com.zsim.core.components.InventoryComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.resources.ResourceType;

public final class MedicalCare {

    private MedicalCare() {
    }

    public static ResourceType availableTreatment(HealthComponent health, InventoryComponent inventory, long time) {
        if (health == null || inventory == null) {
            return null;
        }
        if (health.hasWoundComplication() && inventory.has(ResourceType.ANTIBIOTICS, 1)) {
            return ResourceType.ANTIBIOTICS;
        }
        if (health.hasUntreatedWound() && inventory.has(ResourceType.BANDAGES, 1)) {
            return ResourceType.BANDAGES;
        }
        if (health.hasWoundAtRisk() && inventory.has(ResourceType.DISINFECTANT, 1)) {
            return ResourceType.DISINFECTANT;
        }
        return health.canRelievePain(time) && inventory.has(ResourceType.PAINKILLERS, 1)
                ? ResourceType.PAINKILLERS : null;
    }

    public static ResourceType missingSupply(Entity human, HealthComponent health, InventoryComponent inventory) {
        if (health == null || inventory == null) {
            return null;
        }
        if (health.hasWoundComplication() && missingAndCanCarry(human, inventory, ResourceType.ANTIBIOTICS)) {
            return ResourceType.ANTIBIOTICS;
        }
        if (health.hasUntreatedWound() && missingAndCanCarry(human, inventory, ResourceType.BANDAGES)) {
            return ResourceType.BANDAGES;
        }
        if (health.hasWoundAtRisk() && missingAndCanCarry(human, inventory, ResourceType.DISINFECTANT)) {
            return ResourceType.DISINFECTANT;
        }
        return null;
    }

    public static boolean isWoundTreatment(ResourceType resource) {
        return resource == ResourceType.BANDAGES || resource == ResourceType.ANTIBIOTICS
                || resource == ResourceType.DISINFECTANT;
    }

    private static boolean missingAndCanCarry(Entity human, InventoryComponent inventory, ResourceType resource) {
        return !inventory.has(resource, 1) && CarryingCapacity.unitsThatFit(human, inventory, resource) > 0;
    }
}
