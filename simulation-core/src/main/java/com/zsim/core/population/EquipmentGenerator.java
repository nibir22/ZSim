package com.zsim.core.population;

import com.zsim.core.combat.WeaponType;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.occupation.OccupationType;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.world.WorldState;

import java.util.Random;

public final class EquipmentGenerator {

    public void generate(WorldState world) {

        SeedManager seeds =
                new SeedManager(world.getSeed());

        for (Entity entity : world.getEntities()) {

            HumanComponent human = entity
                    .getComponent(HumanComponent.class)
                    .orElse(null);

            if (human == null
                    || entity.hasComponent(
                            EquipmentComponent.class
                    )) {

                continue;
            }

            EquipmentComponent equipment =
                    new EquipmentComponent();

            entity.addComponent(equipment);

            if (human.age() < 18) {
                continue;
            }

            Random random = seeds.createRandom(
                    "equipment/" + entity.getId()
            );

            OccupationType occupation = entity
                    .getComponent(OccupationComponent.class)
                    .map(OccupationComponent::getOccupation)
                    .orElse(OccupationType.UNEMPLOYED);

            double firearmChance =
                    occupation == OccupationType.POLICE_OFFICER
                            ? 0.85
                            : 0.04;

            double roll = random.nextDouble();

            if (roll < firearmChance) {

                equipment.equip(WeaponType.FIREARM);

                InventoryComponent inventory = entity
                        .getComponent(InventoryComponent.class)
                        .orElseGet(() -> {

                            var created =
                                    new InventoryComponent();

                            entity.addComponent(created);

                            return created;
                        });

                inventory.add(
                        ResourceType.AMMUNITION,
                        8 + random.nextInt(17)
                );

            } else if (roll < firearmChance + 0.18) {

                equipment.equip(WeaponType.MELEE);
            }
        }
    }
}
