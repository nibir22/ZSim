package com.zsim.core.survival;

import com.zsim.core.components.EquipmentComponent;
import com.zsim.core.components.InventoryComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.stamina.StaminaModel;

public final class CarryingCapacity {

    private static final int BASE_GRAMS = 22_000;

    private CarryingCapacity() {
    }

    public static int maximumGrams(Entity carrier) {
        return (int) Math.round(BASE_GRAMS * StaminaModel.endurance(carrier));
    }

    public static long carriedGrams(Entity carrier, InventoryComponent inventory) {
        int equippedWeight = carrier.getComponent(EquipmentComponent.class)
                .map(equipment -> switch (equipment.getWeapon()) {
                    case UNARMED -> 0;
                    case MELEE -> 1_000;
                    case FIREARM -> 2_000;
                })
                .orElse(0);
        long total = equippedWeight;
        for (var entry : inventory.getResources().entrySet()) {
            total += (long) gramsPerUnit(entry.getKey()) * entry.getValue();
        }
        return total;
    }

    public static int availableGrams(Entity carrier, InventoryComponent inventory) {
        return (int) Math.max(0, maximumGrams(carrier) - carriedGrams(carrier, inventory));
    }

    public static int unitsThatFit(Entity carrier, InventoryComponent inventory, ResourceType resource) {
        return availableGrams(carrier, inventory) / gramsPerUnit(resource);
    }

    public static int gramsPerUnit(ResourceType resource) {
        return switch (resource) {
            case AMMUNITION -> 20;
            case ANTIBIOTICS, PAINKILLERS, BANDAGES, BATTERIES, SEEDS -> 100;
            case DISINFECTANT, MEDICAL_SUPPLIES -> 250;
            case FOOD, CLOTHING -> 500;
            case WATER, GASOLINE, DIESEL, ELECTRONICS, COMMUNICATION_EQUIPMENT, FERTILIZER -> 1_000;
            case WOOD, SPARE_PARTS, TOOLS, WEAPONS -> 2_000;
            case METAL -> 3_000;
        };
    }
}
