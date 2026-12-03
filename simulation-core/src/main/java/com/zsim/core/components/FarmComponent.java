package com.zsim.core.components;

import com.zsim.core.resources.ResourceType;

public final class FarmComponent implements Component {

    public static final long GROWTH_SECONDS = 3 * 86400;
    public static final int SEEDS_PER_CROP = 2;
    private static final int FERTILIZED_YIELD_BONUS = 6;

    private long readyAt = -1;
    private int projectedFood;

    public boolean hasCrop() {
        return readyAt >= 0;
    }

    public boolean isReady(long time) {
        return hasCrop() && time >= readyAt;
    }

    public long getReadyAt() {
        return readyAt;
    }

    public int getProjectedFood() {
        return projectedFood;
    }

    public boolean plant(InventoryComponent stock, long time, double agriculture) {
        if (hasCrop() || !stock.has(ResourceType.SEEDS, SEEDS_PER_CROP)) {
            return false;
        }
        stock.remove(ResourceType.SEEDS, SEEDS_PER_CROP);
        readyAt = time + GROWTH_SECONDS;
        projectedFood = 12 + (int) Math.round(agriculture * 0.12);
        if (stock.remove(ResourceType.FERTILIZER, 1) == 1) {
            projectedFood += FERTILIZED_YIELD_BONUS;
        }
        return true;
    }

    public int harvest(InventoryComponent stock, long time) {
        if (!isReady(time)) {
            return 0;
        }

        int food = projectedFood;
        stock.add(ResourceType.FOOD, food);
        stock.add(ResourceType.SEEDS, SEEDS_PER_CROP);
        readyAt = -1;
        projectedFood = 0;
        return food;
    }
}
