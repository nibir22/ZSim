package com.zsim.core.combat;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.skills.SkillType;
import com.zsim.core.stamina.StaminaModel;

public final class CombatUtilityAI {

    public record Decision(
            double fight,
            double flee
    ) {

        public boolean shouldFight() {

            return fight > flee;
        }
    }

    public Decision evaluate(
            Entity human,
            WeaponType weapon,
            int nearbyZombies
    ) {

        double courage = personality(
                human, PersonalityAttribute.COURAGE
        );

        double aggression = personality(
                human, PersonalityAttribute.AGGRESSION
        );

        double cautiousness = personality(
                human, PersonalityAttribute.CAUTIOUSNESS
        );

        double resilience = personality(
                human, PersonalityAttribute.RESILIENCE
        );

        double combat = skill(human, SkillType.COMBAT);
        double fitness = skill(human, SkillType.FITNESS);

        double fatigue = human
                .getComponent(NeedsComponent.class)
                .map(NeedsComponent::getFatigue)
                .orElse(0.0) / 100.0;

        double health = human
                .getComponent(HealthComponent.class)
                .map(HealthComponent::getHealth)
                .orElse(100.0) / 100.0;

        double stamina = StaminaModel.fraction(human);

        double equipment = switch (weapon) {

            case UNARMED -> 0;
            case MELEE -> 0.18;
            case FIREARM -> 0.38;
        };

        double exhaustionPenalty = switch (weapon) {

            case UNARMED -> (1 - stamina) * 0.40;
            case MELEE -> (1 - stamina) * 0.35;
            case FIREARM -> (1 - stamina) * 0.18;
        };

        double crowdPenalty =
                Math.max(0, nearbyZombies - 1) * 0.15;

        double fight = clamp(
                0.05
                + courage * 0.28
                + aggression * 0.20
                + combat * 0.25
                + fitness * 0.08
                + resilience * 0.08
                + equipment
                - cautiousness * 0.15
                - fatigue * 0.25
                - (1 - health) * 0.45
                - crowdPenalty
                - exhaustionPenalty
        );

        double flee = clamp(
                0.25
                + (1 - courage) * 0.30
                + cautiousness * 0.20
                + fitness * 0.10
                + (1 - health) * 0.25
                + crowdPenalty
                + (1 - stamina) * 0.10
                - aggression * 0.10
        );

        if (!StaminaModel.canAttack(human, weapon)) {

            fight = 0;
        }

        return new Decision(fight, flee);
    }

    public double calculateSuccessChance(
            Entity human,
            WeaponType weapon
    ) {

        double combat = skill(human, SkillType.COMBAT);
        double fitness = skill(human, SkillType.FITNESS);

        double fatigue = human
                .getComponent(NeedsComponent.class)
                .map(NeedsComponent::getFatigue)
                .orElse(0.0) / 100.0;

        double equipmentBonus = switch (weapon) {

            case UNARMED -> 0;
            case MELEE -> 0.10;
            case FIREARM -> 0.15;
        };

        double baseChance = Math.max(
                0.10,
                Math.min(
                        0.95,
                        0.35
                        + combat * 0.40
                        + fitness * 0.10
                        + equipmentBonus
                        - fatigue * 0.25
                )
        );

        double staminaMultiplier =
                StaminaModel.combatMultiplier(human);

        // Physical exhaustion affects melee combat
        // more strongly than firearm combat.
        if (weapon == WeaponType.FIREARM) {

            staminaMultiplier =
                    0.5 + staminaMultiplier * 0.5;
        }

        return Math.max(
                0.05,
                baseChance * staminaMultiplier
        );
    }

    private double personality(
            Entity human,
            PersonalityAttribute attribute
    ) {

        return human
                .getComponent(PersonalityComponent.class)
                .map(personality ->
                        personality.get(attribute))
                .orElse(0.5);
    }

    private double skill(
            Entity human,
            SkillType type
    ) {

        return human
                .getComponent(SkillComponent.class)
                .map(skills ->
                        skills.getLevel(type))
                .orElse(0.0) / 100.0;
    }

    private double clamp(double value) {

        return Math.max(0, Math.min(1, value));
    }
}
