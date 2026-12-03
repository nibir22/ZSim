package com.zsim.core.content;

import com.zsim.core.resources.ResourceType;
import com.zsim.core.world.terrain.TerrainType;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ContentLoaderTest {

    @TempDir
    Path contentDirectory;

    @Test
    void canLoadMapDefinition() throws IOException {

        Files.writeString(
                contentDirectory.resolve("map.json"),
                """
                {
                  "id": "test_map",
                  "name": "Test Map",
                  "width": 10,
                  "height": 10,
                  "tileSize": 5.0,
                  "terrainRegions": [
                    {
                      "x": 0,
                      "y": 0,
                      "width": 2,
                      "height": 2,
                      "terrain": "FOREST"
                    }
                  ],
                  "buildings": [
                    {
                      "id": 1,
                      "templateId": "house_small",
                      "x": 10,
                      "y": 10
                    }
                  ]
                }
                """
        );

        var map = new ContentLoader(contentDirectory)
                .loadMap("map.json");

        assertEquals("test_map", map.id());
        assertEquals(10, map.width());
        assertEquals(1, map.buildings().size());

        assertEquals(
                TerrainType.FOREST,
                map.terrainRegions().getFirst().terrain()
        );
    }

    @Test
    void optionalVehiclesPreserveRequiredNestedMapFields() throws IOException {
        Files.writeString(contentDirectory.resolve("map.json"), """
                {
                  "id": "test", "name": "Test", "width": 10, "height": 10, "tileSize": 5,
                  "terrainRegions": [],
                  "buildings": [{"id": 1, "templateId":"house_small", "y": 10}]
                }
                """);

        assertThrows(java.io.UncheckedIOException.class,
                () -> new ContentLoader(contentDirectory).loadMap("map.json"));
    }

    @Test
    void canLoadBuildingTemplates() throws IOException {

        writeBuildingContent("household");

        var registry = new ContentLoader(contentDirectory)
                .loadBuildingTemplates(
                        "buildings.json",
                        "loot.json"
                );

        assertEquals(1, registry.size());

        var template = registry.get("house_small");

        assertEquals(4, template.residentialCapacity());

        assertEquals(
                ResourceType.FOOD,
                template.lootTable()
                        .getEntries()
                        .getFirst()
                        .resourceType()
        );
    }

    @Test
    void rejectsUnknownLootTable() throws IOException {

        writeBuildingContent("missing_table");

        ContentLoader loader =
                new ContentLoader(contentDirectory);

        assertThrows(
                IllegalArgumentException.class,
                () -> loader.loadBuildingTemplates(
                        "buildings.json",
                        "loot.json"
                )
        );
    }

    @Test
    void rejectsPathsOutsideContentDirectory() {

        ContentLoader loader =
                new ContentLoader(contentDirectory);

        assertThrows(
                IllegalArgumentException.class,
                () -> loader.loadMap("../outside.json")
        );
    }

    private void writeBuildingContent(
            String lootTableId
    ) throws IOException {

        Files.writeString(
                contentDirectory.resolve("loot.json"),
                """
                {
                  "household": [
                    {
                      "resourceType": "FOOD",
                      "probability": 1.0,
                      "minAmount": 5,
                      "maxAmount": 10
                    }
                  ]
                }
                """
        );

        Files.writeString(
                contentDirectory.resolve("buildings.json"),
                """
                [
                  {
                    "id": "house_small",
                    "name": "House",
                    "type": "RESIDENTIAL",
                    "width": 12,
                    "height": 10,
                    "residentialCapacity": 4,
                    "workplaceCapacity": 0,
                    "lootTableId": "%s"
                  }
                ]
                """.formatted(lootTableId)
        );
    }
}
