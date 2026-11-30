package com.zsim.core.entities;

import com.zsim.core.components.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class Entity {

    private final long id;

    private final Map<Class<? extends Component>, Component>
            components = new HashMap<>();

    public Entity(long id) {
        this.id = id;
    }

    public long getId() {
        return id;
    }

    public void addComponent(Component component) {
        Objects.requireNonNull(component);

        components.put(component.getClass(), component);
    }

    public <T extends Component> Optional<T> getComponent(
            Class<T> type
    ) {
        return Optional.ofNullable(
                type.cast(components.get(type))
        );
    }

    public boolean hasComponent(
            Class<? extends Component> type
    ) {
        return components.containsKey(type);
    }

    public void removeComponent(
            Class<? extends Component> type
    ) {
        components.remove(type);
    }
}
