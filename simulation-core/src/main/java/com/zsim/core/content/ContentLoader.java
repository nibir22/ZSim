package com.zsim.core.content;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.zsim.core.resources.LootEntry;
import com.zsim.core.resources.LootTable;

import com.zsim.core.world.buildings.BuildingTemplate;
import com.zsim.core.world.buildings.BuildingTemplateRegistry;
import com.zsim.core.world.buildings.BuildingType;
import com.zsim.core.world.definitions.WorldDefinition;

import com.zsim.core.traits.TraitCatalog;
import com.zsim.core.traits.TraitDefinition;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ContentLoader {

    private final Path contentRoot;
    private final ObjectMapper mapper;

    public ContentLoader(Path contentRoot) {

        this.contentRoot = Objects.requireNonNull(contentRoot)
                .toAbsolutePath()
                .normalize();

        this.mapper = new ObjectMapper()
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    public TraitCatalog loadTraits(String file) {

        List<TraitDefinition> definitions = read(
                file,
                new TypeReference<List<TraitDefinition>>() {}
        );

        return new TraitCatalog(definitions);
    }

    public ScenarioConfig loadScenario(String file) {
        return readWithOptionalProperties(file, ScenarioConfig.class);
    }

    public WorldDefinition loadMap(String file) {
        return readWithOptionalProperties(file, WorldDefinition.class);
    }

    public BuildingTemplateRegistry loadBuildingTemplates(
            String templatesFile,
            String lootTablesFile
    ) {

        Map<String, List<LootEntry>> lootTables =
                read(lootTablesFile,
                        new TypeReference<
                                Map<String, List<LootEntry>>
                        >() {});

        List<BuildingTemplateData> templates;
        try {
            templates = mapper.readerFor(new TypeReference<List<BuildingTemplateData>>() {})
                    .without(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
                    .readValue(resolve(templatesFile).toFile());
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to load content: " + templatesFile, exception);
        }

        BuildingTemplateRegistry registry =
                new BuildingTemplateRegistry();

        for (BuildingTemplateData data : templates) {

            List<LootEntry> lootEntries =
                    lootTables.get(data.lootTableId());

            if (lootEntries == null) {
                throw new IllegalArgumentException(
                        "Unknown loot table: "
                                + data.lootTableId()
                                + " for building "
                                + data.id()
                );
            }

            registry.register(new BuildingTemplate(
                    data.id(),
                    data.name(),
                    data.type(),
                    data.width(),
                    data.height(),
                    data.residentialCapacity(),
                    data.workplaceCapacity(),
                    new LootTable(lootEntries),
                    Boolean.TRUE.equals(data.well()),
                    data.residentialUnits() == null ? 1 : data.residentialUnits(),
                    Boolean.TRUE.equals(data.generator()),
                    Boolean.TRUE.equals(data.rainCatchment())
            ));
        }

        return registry;
    }

    private Path resolve(String file) {

        Path resolved = contentRoot
                .resolve(file)
                .normalize();

        if (!resolved.startsWith(contentRoot)) {
            throw new IllegalArgumentException(
                    "Content path is outside the content directory: "
                            + file
            );
        }

        return resolved;
    }

    private <T> T readWithOptionalProperties(String file, Class<T> type) {
        try {
            return mapper.readerFor(type)
                    .without(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
                    .readValue(resolve(file).toFile());
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to load content: " + file, exception);
        }
    }

    private <T> T read(
            String file,
            TypeReference<T> type
    ) {

        try {
            return mapper.readValue(
                    resolve(file).toFile(), type
            );
        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "Failed to load content: " + file,
                    exception
            );
        }
    }

    public record BuildingTemplateData(
            @JsonProperty(required = true) String id,
            @JsonProperty(required = true) String name,
            @JsonProperty(required = true) BuildingType type,
            @JsonProperty(required = true) double width,
            @JsonProperty(required = true) double height,
            @JsonProperty(required = true) int residentialCapacity,
            @JsonProperty(required = true) int workplaceCapacity,
            @JsonProperty(required = true) String lootTableId,
            Boolean well,
            Integer residentialUnits,
            Boolean generator,
            Boolean rainCatchment
    ) {
    }
}
