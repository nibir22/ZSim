package com.zsim.core.world.buildings;

import com.zsim.core.resources.LootEntry;
import com.zsim.core.resources.LootTable;
import com.zsim.core.resources.ResourceType;

import java.util.List;

public final class DefaultBuildingTemplates {

    private DefaultBuildingTemplates() {
    }

    public static BuildingTemplateRegistry createRegistry() {

        BuildingTemplateRegistry registry =
                new BuildingTemplateRegistry();

        registry.register(new BuildingTemplate(
                "house_small",
                "Residential House",
                BuildingType.RESIDENTIAL,
                12, 10,
                4, 0,
                new LootTable(List.of(
                        new LootEntry(ResourceType.FOOD, 0.95, 5, 40),
                        new LootEntry(ResourceType.WATER, 0.90, 5, 30),
                        new LootEntry(ResourceType.ANTIBIOTICS, 0.05, 1, 5),
                        new LootEntry(ResourceType.PAINKILLERS, 0.65, 1, 10),
                        new LootEntry(ResourceType.TOOLS, 0.40, 1, 5)
                ))
        ));

        registry.register(new BuildingTemplate(
                "hospital_medium",
                "Hospital",
                BuildingType.HOSPITAL,
                80, 60,
                0, 120,
                new LootTable(List.of(
                        new LootEntry(ResourceType.ANTIBIOTICS, 0.90, 20, 200),
                        new LootEntry(ResourceType.PAINKILLERS, 0.95, 50, 300),
                        new LootEntry(ResourceType.BANDAGES, 0.95, 100, 500),
                        new LootEntry(ResourceType.MEDICAL_SUPPLIES, 0.95, 100, 800),
                        new LootEntry(ResourceType.FOOD, 0.70, 50, 200),
                        new LootEntry(ResourceType.WATER, 0.90, 100, 500)
                ))
        ));

        registry.register(new BuildingTemplate(
                "pharmacy_small",
                "Pharmacy",
                BuildingType.PHARMACY,
                20, 15,
                0, 6,
                new LootTable(List.of(
                        new LootEntry(ResourceType.ANTIBIOTICS, 0.85, 5, 60),
                        new LootEntry(ResourceType.PAINKILLERS, 0.95, 20, 150),
                        new LootEntry(ResourceType.BANDAGES, 0.85, 10, 80),
                        new LootEntry(ResourceType.DISINFECTANT, 0.90, 10, 50)
                ))
        ));

        registry.register(new BuildingTemplate(
                "police_station",
                "Police Station",
                BuildingType.POLICE_STATION,
                40, 30,
                0, 30,
                new LootTable(List.of(
                        new LootEntry(ResourceType.WEAPONS, 0.90, 5, 30),
                        new LootEntry(ResourceType.AMMUNITION, 0.90, 100, 1000),
                        new LootEntry(ResourceType.FOOD, 0.50, 10, 80),
                        new LootEntry(ResourceType.COMMUNICATION_EQUIPMENT, 0.95, 5, 25)
                ))
        ));

        registry.register(new BuildingTemplate(
                "warehouse_large",
                "Food Warehouse",
                BuildingType.WAREHOUSE,
                100, 70,
                0, 50,
                new LootTable(List.of(
                        new LootEntry(ResourceType.FOOD, 0.95, 1000, 8000),
                        new LootEntry(ResourceType.WATER, 0.85, 500, 3000),
                        new LootEntry(ResourceType.TOOLS, 0.70, 10, 100)
                ))
        ));

        registry.register(new BuildingTemplate(
                "farm_small",
                "Farmhouse",
                BuildingType.FARM,
                25, 20,
                6, 4,
                new LootTable(List.of(
                        new LootEntry(ResourceType.FOOD, 0.95, 50, 300),
                        new LootEntry(ResourceType.WATER, 0.90, 50, 200),
                        new LootEntry(ResourceType.SEEDS, 0.90, 20, 200),
                        new LootEntry(ResourceType.TOOLS, 0.90, 5, 30),
                        new LootEntry(ResourceType.DIESEL, 0.75, 20, 200)
                ))
        ));

        return registry;
    }
}