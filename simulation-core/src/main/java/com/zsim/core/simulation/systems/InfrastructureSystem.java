package com.zsim.core.simulation.systems;

import com.zsim.core.components.BuildingComponent;
import com.zsim.core.components.BuildingPowerComponent;
import com.zsim.core.components.HealthComponent;
import com.zsim.core.components.HumanComponent;
import com.zsim.core.components.InventoryComponent;
import com.zsim.core.components.OutbreakAwarenessComponent;
import com.zsim.core.components.PositionComponent;
import com.zsim.core.components.SkillComponent;
import com.zsim.core.components.StructuralIntegrityComponent;
import com.zsim.core.components.ThreatComponent;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.infrastructure.InfrastructureConfig;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.skills.SkillType;
import com.zsim.core.sound.SoundEvent;
import com.zsim.core.sound.SoundType;
import com.zsim.core.world.WorldState;

import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class InfrastructureSystem {

    public enum Service {
        CELLULAR("Cellular network", InfrastructureConfig.CELLULAR_FAILURE),
        ELECTRICITY("Electrical grid", InfrastructureConfig.ELECTRICITY_FAILURE),
        WATER("Municipal water", InfrastructureConfig.WATER_FAILURE);

        private final String label;
        private final long failureDelay;

        Service(String label, long failureDelay) {
            this.label = label;
            this.failureDelay = failureDelay;
        }
    }

    private final BuildingVisibility visibility = new BuildingVisibility();
    private Collection<Entity> indexedEntities = List.of();
    private List<Entity> generatorSites = List.of();
    private final EnumSet<Service> failed = EnumSet.noneOf(Service.class);

    public void update(WorldState world, long outbreakTime, long time, EventChronicle chronicle) {
        update(world, outbreakTime, time, chronicle, null);
    }

    public void update(WorldState world, long outbreakTime, long time, EventChronicle chronicle,
                       ZombieBehaviorSystem zombies) {
        for (Service service : Service.values()) {
            if (time - outbreakTime >= service.failureDelay && failed.add(service)) {
                chronicle.publish(world, outbreakTime + service.failureDelay, EventCategory.INFRASTRUCTURE,
                        EventImportance.IMPORTANT, service.label + " failed.");
            }
        }

        if (!isOperating(Service.ELECTRICITY)) {
            updateGenerators(world, time, chronicle, zombies);
        }
    }

    private void updateGenerators(WorldState world, long time, EventChronicle chronicle, ZombieBehaviorSystem zombies) {
        Collection<Entity> entities = world.getEntities();
        if (entities != indexedEntities) {
            generatorSites = entities.stream().filter(entity -> entity.hasComponent(BuildingPowerComponent.class)).toList();
            indexedEntities = entities;
        }
        if (generatorSites.isEmpty()) {
            return;
        }

        visibility.initialize(world);
        Map<Long, Boolean> operators = new HashMap<>();
        for (Entity human : entities) {
            if (!human.hasComponent(OutbreakAwarenessComponent.class)
                    || human.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(0) < 13
                    || !human.getComponent(HealthComponent.class).map(HealthComponent::isAlive).orElse(false)
                    || human.getComponent(ThreatComponent.class).map(ThreatComponent::isActivelyFleeing).orElse(false)) {
                continue;
            }

            PositionComponent position = human.getComponent(PositionComponent.class).orElse(null);
            if (position == null) {
                continue;
            }
            long id = visibility.buildingAt(position.x(), position.y());
            Entity building = world.getEntity(id).orElse(null);
            if (building != null && building.hasComponent(BuildingPowerComponent.class)) {
                boolean mechanic = human.getComponent(SkillComponent.class).map(skills ->
                        skills.getLevel(SkillType.MECHANICS) >= InfrastructureConfig.GENERATOR_SERVICE_SKILL).orElse(false);
                operators.merge(id, mechanic, (first, second) -> first || second);
            }
        }

        for (Entity building : generatorSites) {
            BuildingPowerComponent power = building.getComponent(BuildingPowerComponent.class).orElseThrow();
            boolean wasOperating = power.isOperating();
            Boolean mechanic = operators.get(building.getId());
            power.update(time, mechanic != null && usable(building), Boolean.TRUE.equals(mechanic),
                    building.getComponent(InventoryComponent.class).orElse(null));
            if (wasOperating != power.isOperating()) {
                var structure = building.getComponent(BuildingComponent.class).orElseThrow();
                chronicle.publish(world, time, EventCategory.INFRASTRUCTURE, EventImportance.IMPORTANT,
                        structure.name() + " (#" + building.getId() + ") "
                                + (power.isOperating() ? "started its backup generator." : "lost backup power."));
            }
            if (power.isOperating() && zombies != null) {
                var origin = building.getComponent(PositionComponent.class).orElseThrow();
                var structure = building.getComponent(BuildingComponent.class).orElseThrow();
                zombies.emitSound(new SoundEvent(building.getId(), SoundType.GENERATOR,
                        origin.x() + structure.width() / 2, origin.y() + structure.height() / 2, time, time + 60));
            }
        }
    }

    public boolean isBuildingPowered(Entity building) {
        return usable(building) && (isOperating(Service.ELECTRICITY)
                || building.getComponent(BuildingPowerComponent.class).map(BuildingPowerComponent::isOperating).orElse(false));
    }

    private boolean usable(Entity building) {
        return building.getComponent(StructuralIntegrityComponent.class)
                .map(structure -> structure.getIntegrity() >= 40).orElse(false);
    }

    public boolean isOperating(Service service) {
        return !failed.contains(service);
    }
}
