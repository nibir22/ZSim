package com.zsim.core.entities;

import com.zsim.core.components.Component;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

public final class Entity {

    private static final AtomicInteger NEXT_COMPONENT_SLOT = new AtomicInteger();
    private static final ClassValue<Integer> COMPONENT_SLOTS = new ClassValue<>() {
        @Override
        protected Integer computeValue(Class<?> type) {
            return NEXT_COMPONENT_SLOT.getAndIncrement();
        }
    };
    private static final Component[] EMPTY = new Component[0];

    private final long id;
    private Component[] components = EMPTY;

    public Entity(long id) {
        this.id = id;
    }

    public long getId() {
        return id;
    }

    public void addComponent(Component component) {
        Objects.requireNonNull(component);

        int slot = COMPONENT_SLOTS.get(component.getClass());
        if (slot >= components.length) {
            int length = Math.max(slot + 1, Math.max(8, components.length * 2));
            components = Arrays.copyOf(components, length);
        }
        components[slot] = component;
    }

    public <T extends Component> Optional<T> getComponent(
            Class<T> type
    ) {
        return Optional.ofNullable(
                type.cast(componentAt(COMPONENT_SLOTS.get(type)))
        );
    }

    public boolean hasComponent(
            Class<? extends Component> type
    ) {
        return type != null && componentAt(COMPONENT_SLOTS.get(type)) != null;
    }

    public void removeComponent(
            Class<? extends Component> type
    ) {
        if (type != null) {
            int slot = COMPONENT_SLOTS.get(type);
            if (slot < components.length) {
                components[slot] = null;
            }
        }
    }

    private Component componentAt(int slot) {
        return slot < components.length ? components[slot] : null;
    }
}
