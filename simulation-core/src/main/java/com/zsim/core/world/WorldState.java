package com.zsim.core.world;

import com.zsim.core.components.EvacuatedComponent;
import com.zsim.core.components.LakeFerry;
import com.zsim.core.entities.Entity;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.world.definitions.EvacuationExit;
import com.zsim.core.world.terrain.TileMap;

import java.util.ArrayList;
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
    private final List<EvacuationExit> evacuationExits;
    private final Map<Long, Entity> evacuated = new LinkedHashMap<>();

    private final List<Entity> ferries = new ArrayList<>();
    private List<Entity> entitySnapshot;
    private final Map<Long, Entity> entities =
            new LinkedHashMap<>();

    public WorldState(
            String name,
            long seed,
            TileMap tileMap
    ) {
        this(name, seed, tileMap, List.of());
    }

    public WorldState(String name, long seed, TileMap tileMap, List<EvacuationExit> evacuationExits) {
        this.name = Objects.requireNonNull(name);
        this.seed = seed;
        this.tileMap = Objects.requireNonNull(tileMap);
        this.evacuationExits = List.copyOf(evacuationExits);
        this.evacuationExits.forEach(exit -> exit.validate(tileMap));
    }

    public void addEntity(Entity entity) {
        Objects.requireNonNull(entity);

        if (evacuated.containsKey(entity.getId()) || entities.putIfAbsent(entity.getId(), entity) != null) {
            throw new IllegalArgumentException(
                    "Duplicate entity ID: " + entity.getId()
            );
        }
        entitySnapshot = null;
        if (entity.hasComponent(LakeFerry.class)) {
            ferries.add(entity);
        }
    }

    public List<Entity> getFerries() {
        return List.copyOf(ferries);
    }

    public boolean hasFerryConnection(GridPoint from, GridPoint to) {
        for (Entity ferry : ferries) {
            if (ferry.getComponent(LakeFerry.class).orElseThrow().departure(tileMap, from, to) != null) {
                return true;
            }
        }
        return false;
    }

    public Optional<Entity> getEntity(long id) {
        return Optional.ofNullable(entities.get(id));
    }

    public List<EvacuationExit> getEvacuationExits() {
        return evacuationExits;
    }

    public Optional<Entity> getRecordedEntity(long id) {
        Entity active = entities.get(id);
        return Optional.ofNullable(active == null ? evacuated.get(id) : active);
    }

    public int getEvacuatedCount() {
        return evacuated.size();
    }

    public void archiveEvacuee(Entity entity) {
        if (entities.get(entity.getId()) != entity || !entity.hasComponent(EvacuatedComponent.class)) {
            throw new IllegalArgumentException("Expected an active entity with a recorded evacuation.");
        }
        removeEntity(entity.getId());
        evacuated.put(entity.getId(), entity);
    }

    public void removeEntity(long id) {
        Entity removed = entities.remove(id);
        if (removed != null) {
            entitySnapshot = null;
            if (removed.hasComponent(LakeFerry.class)) {
                ferries.remove(removed);
            }
        }
    }

    public Collection<Entity> getEntities() {
        if (entitySnapshot == null) {
            entitySnapshot = List.copyOf(entities.values());
        }
        return entitySnapshot;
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