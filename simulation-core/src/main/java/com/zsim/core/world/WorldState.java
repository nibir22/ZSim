package com.zsim.core.world;

import com.zsim.core.entities.Entity;
import com.zsim.core.world.terrain.TileMap;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class WorldState {

    private final String name;
    private final long seed;
    private final TileMap tileMap;

    private final Map<Long, Entity> entities =
            new LinkedHashMap<>();

    public WorldState(
            String name,
            long seed,
            TileMap tileMap
    ) {
        this.name = Objects.requireNonNull(name);
        this.seed = seed;
        this.tileMap = Objects.requireNonNull(tileMap);
    }

    public void addEntity(Entity entity) {
        Objects.requireNonNull(entity);

        if (entities.putIfAbsent(entity.getId(), entity) != null) {
            throw new IllegalArgumentException(
                    "Duplicate entity ID: " + entity.getId()
            );
        }
    }

    public Optional<Entity> getEntity(long id) {
        return Optional.ofNullable(entities.get(id));
    }

    public void removeEntity(long id) {
        entities.remove(id);
    }

    public Collection<Entity> getEntities() {
        return List.copyOf(entities.values());
    }

    public int getEntityCount() {
        return entities.size();
    }

    public String getName() {
        return name;
    }

    public long getSeed() {
        return seed;
    }

    public TileMap getTileMap() {
        return tileMap;
    }
}