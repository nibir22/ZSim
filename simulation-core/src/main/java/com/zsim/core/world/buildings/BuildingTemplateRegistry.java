package com.zsim.core.world.buildings;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Collection;
import java.util.List;

public final class BuildingTemplateRegistry {

    private final Map<String, BuildingTemplate> templates =
            new LinkedHashMap<>();

    public void register(BuildingTemplate template) {
        Objects.requireNonNull(template);

        if (templates.putIfAbsent(template.id(), template) != null) {
            throw new IllegalArgumentException(
                    "Duplicate building template: " + template.id()
            );
        }
    }

    public BuildingTemplate get(String id) {
        BuildingTemplate template = templates.get(id);

        if (template == null) {
            throw new IllegalArgumentException(
                    "Unknown building template: " + id
            );
        }

        return template;
    }

    public boolean contains(String id) {
        return templates.containsKey(id);
    }

    public Collection<BuildingTemplate> getAll() {
        return List.copyOf(templates.values());
    }

    public int size() {
        return templates.size();
    }
}