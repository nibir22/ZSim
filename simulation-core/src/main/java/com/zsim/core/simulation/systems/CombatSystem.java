package com.zsim.core.simulation.systems;

import com.zsim.core.defense.BuildingDefenseSystem;

import com.zsim.core.world.WorldState;

import com.zsim.core.spatial.SpatialIndex;

import com.zsim.core.perception.BuildingVisibility;

import com.zsim.core.combat.CombatUtilityAI;
import com.zsim.core.combat.WeaponType;
import com.zsim.core.stamina.StaminaModel;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.sound.SoundEvent;
import com.zsim.core.sound.SoundType;
import com.zsim.core.social.FactionPolicy;
import com.zsim.core.zombie.ZombieConfig;

import java.util.List;

public final class CombatSystem {

    private static final long ATTACK_INTERVAL = 5;

    private static final double MELEE_RANGE = 2.5;
    private static final double FIREARM_RANGE = 20;
    private static final double QUIET_PERIMETER_DEFENSE_RANGE = 8;

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    private WorldState combatWorld;

    private final SpatialIndex zombiesNearby =
            new SpatialIndex(40);

    private final CombatUtilityAI utilityAI =
            new CombatUtilityAI();

    public void update(
            WorldState world,
            List<Entity> humans,
            ZombieBehaviorSystem zombieBehavior,
            long time
    ) {

        visibility.initialize(world);

        combatWorld = world;

        try {

            update(humans, zombieBehavior, time);

        } finally {

            combatWorld = null;
        }
    }

    // Retained for isolated unit tests without buildings.
    public void update(
            List<Entity> humans,
            ZombieBehaviorSystem zombieBehavior,
            long time
    ) {

        List<Entity> zombies = humans.stream()
                .filter(this::isActiveZombie)
                .toList();

        zombiesNearby.clear();

        for (Entity zombie : zombies) {
            zombiesNearby.insert(zombie);
        }

        for (Entity human : humans) {

            boolean alive = human
                    .getComponent(HealthComponent.class)
                    .map(HealthComponent::isAlive)
                    .orElse(false);

            if (!alive || zombies.isEmpty()) {

                disengage(human);

                continue;
            }

            updateHuman(
                    human,
                    zombieBehavior,
                    time
            );
        }
    }

    private void updateHuman(
            Entity human,
            ZombieBehaviorSystem zombieBehavior,
            long time
    ) {

        HumanComponent identity = human
                .getComponent(HumanComponent.class)
                .orElse(null);

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        ActivityComponent activity = human
                .getComponent(ActivityComponent.class)
                .orElse(null);

        MovementComponent movement = human
                .getComponent(MovementComponent.class)
                .orElse(null);

        if (identity == null
                || identity.age() < 18
                || position == null
                || activity == null
                || movement == null) {

            disengage(human);

            return;
        }

        Entity nearest = null;

        double nearestDistance =
                Double.POSITIVE_INFINITY;

        int nearbyZombies = 0;

        for (Entity zombie : zombiesNearby.findWithin(
                position.x(),
                position.y(),
                ZombieConfig.HUMAN_DETECTION_RADIUS
        )) {

            boolean visible =
                    visibility.canSee(human, zombie)
                    || BuildingDefenseSystem.canDefend(
                            combatWorld,
                            visibility,
                            human,
                            zombie,
                            time
                    );

            if (!isActiveZombie(zombie) || !visible) {
                continue;
            }

            PositionComponent target = zombie
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (target == null) {
                continue;
            }

            double distance = Math.hypot(
                    target.x() - position.x(),
                    target.y() - position.y()
            );

            if (distance >
                    ZombieConfig.HUMAN_DETECTION_RADIUS) {

                continue;
            }

            nearbyZombies++;

            if (distance < nearestDistance) {

                nearest = zombie;
                nearestDistance = distance;
            }
        }

        if (nearest == null) {

            disengage(human);

            return;
        }

        CombatComponent combat = human
                .getComponent(CombatComponent.class)
                .orElseGet(() -> {

                    var created = new CombatComponent();

                    human.addComponent(created);

                    return created;
                });

        WeaponType weapon = getUsableWeapon(human);
        if (weapon == WeaponType.FIREARM && nearestDistance > QUIET_PERIMETER_DEFENSE_RANGE
                && FactionPolicy.keepsQuietAt(combatWorld, human, position.x(), position.y())) {
            weapon = WeaponType.UNARMED;
        }

        CombatUtilityAI.Decision decision =
                utilityAI.evaluate(
                        human,
                        weapon,
                        nearbyZombies
                );

        combat.setUtilities(
                decision.fight(),
                decision.flee()
        );

        double range = weapon == WeaponType.FIREARM
                ? FIREARM_RANGE
                : MELEE_RANGE;

        // Small hysteresis discourages rapid switching
        // between fighting and fleeing.
        double commitmentBonus =
                combat.isFighting() ? 0.05 : 0;

        boolean shouldFight =
                StaminaModel.canAttack(human, weapon)
                && decision.fight() + commitmentBonus
                        > decision.flee()
                && (weapon == WeaponType.FIREARM || nearestDistance <= range);

        if (!shouldFight) {

            disengage(human);

            return;
        }

        PositionComponent targetPosition = nearest
                .getComponent(PositionComponent.class)
                .orElseThrow();

        rememberThreat(
                human,
                nearest,
                targetPosition,
                time
        );

        combat.beginCombat(nearest.getId());

        human.getComponent(ShelterSeekingComponent.class)
                .ifPresent(ShelterSeekingComponent::clear);

        human.getComponent(ScavengingComponent.class)
                .ifPresent(ScavengingComponent::cancel);

        stopMovement(human);

        activity.setCurrentActivity(
                ActivityType.FIGHTING
        );

        activity.setIntendedActivity(
                ActivityType.FIGHTING
        );

        if (nearestDistance > range || time < combat.getNextAttackTime()) {
            return;
        }

        attack(
                human,
                nearest,
                combat,
                weapon,
                position,
                zombieBehavior,
                time
        );
    }

    private void attack(
            Entity human,
            Entity target,
            CombatComponent combat,
            WeaponType weapon,
            PositionComponent position,
            ZombieBehaviorSystem zombieBehavior,
            long time
    ) {

        if (!isActiveZombie(target)) {
            return;
        }

        if (!StaminaModel.canAttack(human, weapon)) {

            disengage(human);

            return;
        }

        if (weapon.requiresAmmunition()) {

            InventoryComponent inventory = human
                    .getComponent(InventoryComponent.class)
                    .orElse(null);

            if (inventory == null
                    || inventory.remove(
                            ResourceType.AMMUNITION, 1
                    ) != 1) {

                disengage(human);

                return;
            }

            // Every attempted shot creates a sound,
            // including unsuccessful attacks.
            zombieBehavior.emitSound(
                    new SoundEvent(
                            human.getId(),
                            SoundType.GUNFIRE,
                            position.x(),
                            position.y(),
                            time,
                            time + 15
                    )
            );
        }

        combat.recordAttack(
                time + ATTACK_INTERVAL
        );

        double successChance =
                utilityAI.calculateSuccessChance(
                        human, weapon
                );

        StaminaModel.consumeAttack(human, weapon);

        double roll = human
                .getComponent(MovementComponent.class)
                .orElseThrow()
                .getRandom()
                .nextDouble();

        if (roll >= successChance) {
            return;
        }

        ZombieHealthComponent health = target
                .getComponent(ZombieHealthComponent.class)
                .orElseGet(() -> {

                    var created =
                            new ZombieHealthComponent();

                    target.addComponent(created);

                    return created;
                });

        health.damage(weapon.getDamage());

        if (health.isDestroyed()) {

            destroyZombie(target);

            combat.recordKill();

            disengage(human);

            System.out.println(
                    "Agent #" + human.getId()
                    + " destroyed zombie #"
                    + target.getId()
            );
        }
    }

    private WeaponType getUsableWeapon(Entity human) {

        WeaponType weapon = human
                .getComponent(EquipmentComponent.class)
                .map(EquipmentComponent::getWeapon)
                .orElse(WeaponType.UNARMED);

        if (!weapon.requiresAmmunition()) {

            return weapon;
        }

        boolean ammunitionAvailable = human
                .getComponent(InventoryComponent.class)
                .map(inventory ->
                        inventory.getAmount(
                                ResourceType.AMMUNITION
                        ) > 0)
                .orElse(false);

        return ammunitionAvailable
                ? weapon
                : WeaponType.UNARMED;
    }

    private void rememberThreat(
            Entity human,
            Entity zombie,
            PositionComponent position,
            long time
    ) {

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElseGet(() -> {

                    var created = new ThreatComponent();

                    human.addComponent(created);

                    return created;
                });

        threat.observe(
                zombie.getId(),
                position.x(),
                position.y(),
                time
        );
    }

    private boolean isActiveZombie(Entity entity) {

        return entity
                .getComponent(ZombieComponent.class)
                .map(ZombieComponent::isActive)
                .orElse(false);
    }

    private void destroyZombie(Entity zombie) {

        zombie.getComponent(ZombieComponent.class)
                .orElseThrow()
                .destroy();

        stopMovement(zombie);
    }

    private void disengage(Entity human) {

        human.getComponent(CombatComponent.class)
                .ifPresent(combat -> {

                    if (!combat.isFighting()) {
                        return;
                    }

                    combat.disengage();

                    human.getComponent(ActivityComponent.class)
                            .ifPresent(activity -> {

                                activity.setCurrentActivity(
                                        ActivityType.IDLE
                                );

                                activity.setIntendedActivity(
                                        ActivityType.IDLE
                                );
                            });
                });
    }

    private void stopMovement(Entity entity) {

        entity.getComponent(MovementComponent.class)
                .ifPresent(MovementComponent::clearDestination);

        entity.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);
    }
}
