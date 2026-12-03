package com.zsim.core.defense;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.skills.SkillType;
import com.zsim.core.stamina.StaminaModel;
import com.zsim.core.world.WorldState;
import com.zsim.core.zombie.ZombieState;
import com.zsim.core.zombie.ZombieVariant;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class BuildingDefenseSystem {

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    private static final long PRESSURE_MEMORY = 120;

    public void updateConstruction(
            WorldState world,
            List<Entity> humans,
            long time
    ) {

        visibility.initialize(world);

        Set<Long> assignedBuilders = new HashSet<>();
        Set<Long> dangerousBuildings = new HashSet<>();

        for (Entity entity : humans) {

            boolean activeZombie = entity
                    .getComponent(ZombieComponent.class)
                    .map(ZombieComponent::isActive)
                    .orElse(false);

            if (!activeZombie) {
                continue;
            }

            entity.getComponent(PositionComponent.class)
                    .ifPresent(position -> {

                        long id = visibility.buildingAt(
                                position.x(), position.y()
                        );

                        if (id >= 0) {
                            dangerousBuildings.add(id);
                        }
                    });

            entity.getComponent(BarricadePressureComponent.class)
                    .filter(pressure ->
                            time - pressure.simulationTime()
                                    < PRESSURE_MEMORY)
                    .ifPresent(pressure ->
                            dangerousBuildings.add(
                                    pressure.buildingId()
                            ));
        }

        for (Entity human : humans) {

            ConstructionComponent task = human
                    .getComponent(ConstructionComponent.class)
                    .orElse(null);

            if (!human.hasComponent(OutbreakAwarenessComponent.class) || !StaminaModel.appliesTo(human)) {

                if (task != null) {
                    task.clear();
                }

                continue;
            }

            if (!canWork(human)) {

                cancel(human, task);

                ActivityType activity = human
                        .getComponent(ActivityComponent.class)
                        .map(ActivityComponent::getCurrentActivity)
                        .orElse(ActivityType.IDLE);

                if (activity == ActivityType.RECREATION
                        && StaminaModel.fraction(human) < 0.25) {

                    setActivity(human, ActivityType.RESTING);
                }

                continue;
            }

            PositionComponent position = human
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (position == null) {
                continue;
            }

            long buildingId = visibility.buildingAt(
                    position.x(), position.y()
            );

            boolean registeredShelter = human
                    .getComponent(ResidenceComponent.class)
                    .map(residence ->
                            residence.getPreferredShelterId()
                                    .orElse(-1) == buildingId)
                    .orElse(false);

            Entity building = world
                    .getEntity(buildingId)
                    .orElse(null);

            if (buildingId < 0
                    || !registeredShelter
                    || building == null
                    || dangerousBuildings.contains(buildingId)
                    || assignedBuilders.contains(buildingId)
                    || !isHabitable(building)) {

                cancel(human, task);

                continue;
            }

            FortificationComponent fortification = building
                    .getComponent(FortificationComponent.class)
                    .orElseGet(() -> {

                        var created =
                                new FortificationComponent(false, false);

                        building.addComponent(created);

                        return created;
                    });

            boolean beingDismantled = building
                    .getComponent(
                            BarricadeDismantlingComponent.class
                    )
                    .map(work ->
                            time - work.simulationTime() < 120)
                    .orElse(false);

            if (beingDismantled) {

                cancel(human, task);

                continue;
            }

            BarricadeLevel desired = desiredLevel(fortification);

            if (desired == null
                    || !canAfford(
                            human, building,
                            fortification, desired
                    )) {

                cancel(human, task);

                continue;
            }

            if (task == null) {

                task = new ConstructionComponent();

                human.addComponent(task);
            }

            if (!task.isActive()
                    || task.getBuildingId() != buildingId
                    || task.getTargetLevel() != desired) {

                task.begin(buildingId, desired);
            }

            assignedBuilders.add(buildingId);

            setActivity(human, ActivityType.BARRICADING);

            human.getComponent(IndoorMovementComponent.class)
                    .ifPresent(IndoorMovementComponent::reset);

            double skill = constructionSkill(human);

            double progressRate =
                    (0.75 + skill / 100.0 * 0.75)
                    * StaminaModel.physicalCondition(human);

            task.advance(progressRate);

            StaminaModel.getOrCreate(human).consume(0.10);

            if (!task.isComplete()) {
                continue;
            }

            consumeMaterials(
                    human, building,
                    fortification, desired
            );

            fortification.completeConstruction(desired);

            task.clear();

            setActivity(human, ActivityType.RECREATION);

            System.out.println(
                    "Building #" + buildingId
                    + " | Barricade level "
                    + desired.ordinal()
                    + " completed by Agent #"
                    + human.getId()
            );
        }
    }

    private BarricadeLevel desiredLevel(
            FortificationComponent fortification
    ) {

        BarricadeLevel level = fortification.getLevel();

        if (level == BarricadeLevel.NONE) {

            return BarricadeLevel.IMPROVISED;
        }

        // Rebuild damaged defenses before upgrading.
        if (fortification.getDurability()
                < fortification.getMaximumDurability() * 0.5) {

            return level;
        }

        return level == BarricadeLevel.HEAVY
                ? null
                : level.next();
    }

    private boolean canWork(Entity human) {

        int age = human.getComponent(HumanComponent.class)
                .map(HumanComponent::age)
                .orElse(0);

        if (age < 16) {
            return false;
        }

        ActivityType activity = human
                .getComponent(ActivityComponent.class)
                .map(ActivityComponent::getCurrentActivity)
                .orElse(ActivityType.IDLE);

        if (activity != ActivityType.RECREATION
                && activity != ActivityType.IDLE
                && activity != ActivityType.BARRICADING) {

            return false;
        }

        boolean moving = human
                .getComponent(MovementComponent.class)
                .map(MovementComponent::hasDestination)
                .orElse(false);

        boolean fleeing = human
                .getComponent(ThreatComponent.class)
                .map(ThreatComponent::isActivelyFleeing)
                .orElse(false);

        boolean fighting = human
                .getComponent(CombatComponent.class)
                .map(CombatComponent::isFighting)
                .orElse(false);

        NeedsComponent needs = human
                .getComponent(NeedsComponent.class)
                .orElse(null);

        boolean urgentNeeds = needs != null
                && (needs.getHunger() >= 65
                || needs.getThirst() >= 65
                || needs.getFatigue() >= 65);

        return !moving
                && !fleeing
                && !fighting
                && !urgentNeeds
                && !StaminaModel.getOrCreate(human).isExhausted()
                && StaminaModel.fraction(human) >= 0.25;
    }

    private boolean canAfford(
            Entity human,
            Entity building,
            FortificationComponent fortification,
            BarricadeLevel desired
    ) {

        return constructionSkill(human)
                    >= desired.getRequiredSkill()
                && available(
                        human, building, ResourceType.WOOD
                ) >= woodCost(fortification, desired)
                && available(
                        human, building, ResourceType.METAL
                ) >= desired.getMetal()
                && available(
                        human, building, ResourceType.TOOLS
                ) >= desired.getTools();
    }

    private int woodCost(
            FortificationComponent fortification,
            BarricadeLevel desired
    ) {

        if (desired == BarricadeLevel.IMPROVISED
                && !fortification.hasImprovisedMaterials()) {

            return 2;
        }

        return desired.getWood();
    }

    private void consumeMaterials(
            Entity human,
            Entity building,
            FortificationComponent fortification,
            BarricadeLevel desired
    ) {

        consume(
                human, building, ResourceType.WOOD,
                woodCost(fortification, desired)
        );

        consume(
                human, building, ResourceType.METAL,
                desired.getMetal()
        );

        // Tools are reusable and are not consumed.
    }

    private int available(
            Entity human,
            Entity building,
            ResourceType resource
    ) {

        return amount(human, resource)
                + amount(building, resource);
    }

    private int amount(
            Entity entity,
            ResourceType resource
    ) {

        return entity.getComponent(InventoryComponent.class)
                .map(inventory ->
                        inventory.getAmount(resource))
                .orElse(0);
    }

    private void consume(
            Entity human,
            Entity building,
            ResourceType resource,
            int requested
    ) {

        int removed = human
                .getComponent(InventoryComponent.class)
                .map(inventory ->
                        inventory.remove(resource, requested))
                .orElse(0);

        building.getComponent(InventoryComponent.class)
                .ifPresent(inventory ->
                        inventory.remove(
                                resource, requested - removed
                        ));
    }

    private double constructionSkill(Entity human) {

        return human.getComponent(SkillComponent.class)
                .map(skills ->
                        Math.max(
                                skills.getLevel(
                                        SkillType.CONSTRUCTION
                                ),
                                skills.getLevel(
                                        SkillType.CARPENTRY
                                )
                        ))
                .orElse(0.0);
    }

    public boolean canEnter(
            WorldState world,
            Entity entity,
            double fromX,
            double fromY,
            double toX,
            double toY,
            long time
    ) {

        visibility.initialize(world);

        long currentBuilding =
                visibility.buildingAt(fromX, fromY);

        long destinationBuilding =
                visibility.buildingAt(toX, toY);

        if (currentBuilding == destinationBuilding) {
            return true;
        }

        if (currentBuilding >= 0
                && !crossBarrier(
                        world, entity,
                        currentBuilding, true, time
                )) {

            return false;
        }

        if (destinationBuilding >= 0
                && !crossBarrier(
                        world, entity,
                        destinationBuilding, false, time
                )) {

            return false;
        }

        return true;
    }

    private boolean crossBarrier(
            WorldState world,
            Entity entity,
            long buildingId,
            boolean leaving,
            long time
    ) {

        Entity building = world
                .getEntity(buildingId)
                .orElse(null);

        if (building == null) {
            return true;
        }

        FortificationComponent defense = building
                .getComponent(FortificationComponent.class)
                .orElse(null);

        if (defense == null
                || !defense.isBarricaded()) {

            return true;
        }

        ZombieComponent zombie = entity
                .getComponent(ZombieComponent.class)
                .orElse(null);

        if (zombie != null) {

            if (zombie.isActive() && !leaving && zombie.getState() == ZombieState.WANDERING
                    && incidentalCrossing(entity, buildingId)) {
                entity.getComponent(MovementComponent.class).ifPresent(MovementComponent::clearDestination);
                entity.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
                return false;
            }

            if (zombie.isActive()) {

                attackBarrier(
                        entity, zombie, buildingId,
                        defense, time
                );
            }

            return false;
        }

        if (!StaminaModel.appliesTo(entity)) {
            return false;
        }

        boolean resident = entity.getComponent(ResidenceComponent.class)
                .map(residence -> residence.getPreferredShelterId()
                        .orElse(-1) == buildingId)
                .orElse(false);

        boolean staff = defense.hasStaffedPerimeter() && entity.getComponent(OccupationComponent.class)
                .map(occupation -> occupation.getWorkplaceId().orElse(-1) == buildingId)
                .orElse(false);

        if ((resident || staff || leaving) && containsActiveZombie(world, buildingId)) {
            return false;
        }

        if (resident || staff) {
            return true;
        }

        if (leaving || canDismantleStaffedPerimeter(entity, building)) {
            dismantleBarrier(entity, building, defense, time, leaving);
        }

        return false;
    }

    public static boolean canDismantleStaffedPerimeter(Entity human, Entity building) {
        return building.getComponent(FortificationComponent.class)
                .map(FortificationComponent::hasStaffedPerimeter).orElse(false)
                && human.hasComponent(OutbreakAwarenessComponent.class)
                && human.getComponent(ScavengingComponent.class)
                        .map(task -> task.isActive() && task.getTargetBuildingId() == building.getId())
                        .orElse(false);
    }

    private boolean incidentalCrossing(Entity zombie, long buildingId) {
        MovementComponent movement = zombie.getComponent(MovementComponent.class).orElse(null);
        return movement != null && movement.hasDestination()
                && visibility.buildingAt(movement.getDestinationX(), movement.getDestinationY()) != buildingId;
    }

    private void attackBarrier(
            Entity entity,
            ZombieComponent zombie,
            long buildingId,
            FortificationComponent defense,
            long time
    ) {

        entity.addComponent(
                new BarricadePressureComponent(
                        buildingId, time
                )
        );

        ZombieVariant variant = entity
                .getComponent(ZombieVariantComponent.class)
                .map(ZombieVariantComponent::variant)
                .orElse(ZombieVariant.WALKER);

        if (time < zombie.getNextAttackTime()) {
            return;
        }

        defense.damage(variant.getAttackDamage());

        zombie.setNextAttackTime(
                time + variant.getAttackCooldown()
        );

        if (!defense.isBarricaded()) {

            System.out.println(
                    "Building #" + buildingId
                    + " barricade breached by zombie #"
                    + entity.getId()
            );
        }
    }

    private void dismantleBarrier(
            Entity human,
            Entity building,
            FortificationComponent defense,
            long time,
            boolean leaving
    ) {

        boolean fleeing = human
                .getComponent(ThreatComponent.class)
                .map(ThreatComponent::isActivelyFleeing)
                .orElse(false);

        boolean fighting = human
                .getComponent(CombatComponent.class)
                .map(CombatComponent::isFighting)
                .orElse(false);

        if (fleeing || fighting) {
            return;
        }

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElse(null);

        if (movement == null
                || !movement.hasDestination()) {

            return;
        }

        long intendedBuilding = visibility.buildingAt(
                movement.getDestinationX(),
                movement.getDestinationY()
        );

        if (leaving == (intendedBuilding == building.getId())) {
            return;
        }

        boolean alreadyWorkedThisSecond = building
                .getComponent(
                        BarricadeDismantlingComponent.class
                )
                .map(work ->
                        work.simulationTime() == time)
                .orElse(false);

        if (alreadyWorkedThisSecond) {
            return;
        }

        building.addComponent(
                new BarricadeDismantlingComponent(time)
        );

        // Abstract dismantling rate. Higher-level
        // defenses take longer to remove.
        defense.damage(1.0);

        if (!defense.isBarricaded()) {

            System.out.println(
                    "Building #" + building.getId()
                    + " barricade dismantled by Agent #"
                    + human.getId()
            );
        }
    }

    private boolean containsActiveZombie(
            WorldState world,
            long buildingId
    ) {

        for (Entity entity : world.getEntities()) {

            boolean active = entity
                    .getComponent(ZombieComponent.class)
                    .map(ZombieComponent::isActive)
                    .orElse(false);

            if (!active) {
                continue;
            }

            PositionComponent position = entity
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (position != null
                    && visibility.buildingAt(
                            position.x(),
                            position.y()
                    ) == buildingId) {

                return true;
            }
        }

        return false;
    }

    public static boolean canDefend(
            WorldState world,
            BuildingVisibility visibility,
            Entity defender,
            Entity zombie,
            long time
    ) {

        if (world == null) {
            return false;
        }

        BarricadePressureComponent pressure = zombie
                .getComponent(BarricadePressureComponent.class)
                .orElse(null);

        PositionComponent position = defender
                .getComponent(PositionComponent.class)
                .orElse(null);

        if (pressure == null
                || position == null
                || time - pressure.simulationTime() > 5) {

            return false;
        }

        long buildingId = visibility.buildingAt(
                position.x(), position.y()
        );

        if (buildingId != pressure.buildingId()) {
            return false;
        }

        return world.getEntity(buildingId)
                .flatMap(building ->
                        building.getComponent(
                                FortificationComponent.class
                        ))
                .map(FortificationComponent::isBarricaded)
                .orElse(false);
    }

    private boolean isHabitable(Entity building) {

        return building
                .getComponent(StructuralIntegrityComponent.class)
                .map(structure ->
                        structure.getIntegrity() >= 40)
                .orElse(false);
    }

    private void cancel(
            Entity human,
            ConstructionComponent task
    ) {

        if (task != null && task.isActive()) {

            // Keep completed work while the builder
            // rests or temporarily attends other needs.
            ActivityType activity = human
                    .getComponent(ActivityComponent.class)
                    .map(ActivityComponent::getCurrentActivity)
                    .orElse(ActivityType.IDLE);

            if (activity == ActivityType.BARRICADING) {

                setActivity(
                        human, ActivityType.RECREATION
                );
            }
        }
    }

    private void setActivity(
            Entity human,
            ActivityType activity
    ) {

        human.getComponent(ActivityComponent.class)
                .ifPresent(component -> {

                    component.setCurrentActivity(activity);
                    component.setIntendedActivity(activity);
                });
    }
}
