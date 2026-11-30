package com.zsim.core.entities;

import com.zsim.core.components.PositionComponent;
import com.zsim.core.components.StructuralIntegrityComponent;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EntityTest {

    @Test
    void canAddAndRetrieveComponent() {
        Entity entity = new Entity(1);

        entity.addComponent(
                new PositionComponent(100, 200)
        );

        PositionComponent position = entity
                .getComponent(PositionComponent.class)
                .orElseThrow();

        assertEquals(100.0, position.x());
        assertEquals(200.0, position.y());
    }

    @Test
    void canRemoveComponent() {
        Entity entity = new Entity(1);

        entity.addComponent(
                new PositionComponent(100, 200)
        );

        entity.removeComponent(PositionComponent.class);

        assertFalse(
                entity.hasComponent(PositionComponent.class)
        );
    }

    @Test
    void canDamageBuilding() {
        Entity entity = new Entity(1);

        entity.addComponent(
                new StructuralIntegrityComponent(100)
        );

        StructuralIntegrityComponent structure = entity
                .getComponent(
                        StructuralIntegrityComponent.class
                )
                .orElseThrow();

        structure.damage(30);

        assertEquals(70.0, structure.getIntegrity());
        assertFalse(structure.isDestroyed());

        structure.damage(100);

        assertEquals(0.0, structure.getIntegrity());
        assertTrue(structure.isDestroyed());
    }
}
