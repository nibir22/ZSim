package com.zsim.core.ai.utility;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.stamina.StaminaModel;
import com.zsim.core.world.WorldState;

import com.zsim.core.simulation.systems.EvacuationSystem;
import com.zsim.core.survival.Farming;
import com.zsim.core.survival.MedicalCare;
import com.zsim.core.survival.SupplyAssessment;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class SurvivorUtilityAI {

    public DecisionComponent evaluate(
            WorldState world,
            Entity human,
            long time
    ) {

        DecisionComponent decision = human
                .getComponent(DecisionComponent.class)
                .orElseGet(() -> {

                    var created = new DecisionComponent();

                    human.addComponent(created);

                    return created;
                });

        List<ActionEvaluation> actions =
                new ArrayList<>();

        NeedsComponent needs = human
                .getComponent(NeedsComponent.class)
                .orElse(null);

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        InventoryComponent inventory = human
                .getComponent(InventoryComponent.class)
                .orElse(null);

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElse(null);

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        double hunger = needs == null
                ? 0 : needs.getHunger();

        double thirst = needs == null
                ? 0 : needs.getThirst();

        double fatigue = needs == null
                ? 0 : needs.getFatigue();

        double stamina =
                StaminaModel.fraction(human) * 100;

        int food = inventory == null
                ? 0 : inventory.getAmount(ResourceType.FOOD);

        int water = inventory == null
                ? 0 : inventory.getAmount(ResourceType.WATER);

        int age = human.getComponent(HumanComponent.class)
                .map(HumanComponent::age)
                .orElse(30);

        double cautiousness = personality(
                human, PersonalityAttribute.CAUTIOUSNESS
        );

        double discipline = personality(
                human, PersonalityAttribute.DISCIPLINE
        );

        double courage = personality(
                human, PersonalityAttribute.COURAGE
        );

        boolean fighting = human
                .getComponent(CombatComponent.class)
                .map(CombatComponent::isFighting)
                .orElse(false);

        boolean fleeing = threat != null
                && threat.isActivelyFleeing();

        boolean hasShelter = residence != null
                && residence.getPreferredShelterId()
                        .isPresent();

        boolean insideShelter =
                hasShelter
                && position != null
                && inside(
                        world,
                        position,
                        residence.getPreferredShelterId()
                                .getAsLong()
                );

        double danger = 0;

        if (threat != null && position != null) {

            double distance = threat.distanceToDanger(
                    position.x(),
                    position.y(),
                    time
            );

            if (Double.isFinite(distance)) {

                danger = Math.max(
                        0, 100 - distance
                );
            }
        }

        // Immediate emergencies.

        actions.add(fighting
                ? available(
                        SurvivorAction.FIGHT,
                        100,
                        "Currently engaged in combat."
                )
                : unavailable(
                        SurvivorAction.FIGHT,
                        "No active combat."
                ));

        actions.add(fleeing
                ? available(
                        SurvivorAction.FLEE,
                        100,
                        "Immediate threat requires escape."
                )
                : unavailable(
                        SurvivorAction.FLEE,
                        "No immediate escape required."
                ));

        // Rest and sleep.

        actions.add(available(
                SurvivorAction.REST,
                (100 - stamina) * 0.85
                        + fatigue * 0.20,
                "Recover physical stamina."
        ));

        actions.add(available(
                SurvivorAction.SLEEP,
                fatigue * 0.95
                        - danger * 0.20,
                "Recover from fatigue."
        ));

        // Shelter objectives.

        actions.add(!hasShelter
                ? available(
                        SurvivorAction.SEEK_SHELTER,
                        65 + danger * 0.25,
                        "No assigned shelter."
                )
                : unavailable(
                        SurvivorAction.SEEK_SHELTER,
                        "Shelter already assigned."
                ));

        actions.add(hasShelter && !insideShelter
                ? available(
                        SurvivorAction.RETURN_HOME,
                        35
                        + cautiousness * 25
                        + fatigue * 0.30,
                        "Return to preferred shelter."
                )
                : unavailable(
                        SurvivorAction.RETURN_HOME,
                        "Already home or no shelter."
                ));

        // Scavenging considers future needs as well
        // as current hunger and thirst.

        var supplies = SupplyAssessment.assess(
                world, human
        );

        double foodPressure =
                supplies.foodPressure() * 65
                + hunger * 0.30;

        double waterPressure =
                supplies.waterPressure() * 70
                + thirst * 0.35;

        double supplyUtility =
                Math.max(foodPressure, waterPressure)
                + cautiousness * 10
                + discipline * 5
                - fatigue * 0.30
                - danger * 0.25;

        HealthComponent health = human.getComponent(HealthComponent.class).orElse(null);
        ResourceType treatment = MedicalCare.availableTreatment(health, inventory, time);
        ResourceType neededMedicalSupply = MedicalCare.missingSupply(human, health, inventory);

        Entity home = insideShelter ? SupplyAssessment.shelter(world, human) : null;
        boolean waterTreatmentShortage = SupplyAssessment.needsWaterTreatmentSupplies(human, home);
        boolean generatorShortage = SupplyAssessment.missingGeneratorSupply(human, home) != null;
        if (generatorShortage || waterTreatmentShortage) {
            supplyUtility = Math.max(supplyUtility, 58 - danger * 0.4 - fatigue * 0.3);
        }

        Farming.Forecast forecast = Farming.forecastAtHome(world, human, time, supplies);
        boolean harvestShortage = forecast != null && forecast.shortfall() > 0;
        if (harvestShortage) {
            supplyUtility = Math.max(supplyUtility, 52 + forecast.shortagePressure() * 30
                    - danger * 0.40 - fatigue * 0.25);
        }

        boolean shortage =
                supplies.foodDeficit() > 0 || harvestShortage
                || supplies.waterDeficit() > 0
                || neededMedicalSupply != null
                || generatorShortage || waterTreatmentShortage;

        if (neededMedicalSupply != null) {
            supplyUtility = Math.max(supplyUtility, 73 - danger * 0.4 - fatigue * 0.3);
        }

        boolean activeTrip = human
                .getComponent(ScavengingComponent.class)
                .map(ScavengingComponent::isActive)
                .orElse(false);

        boolean pendingDelivery = human
                .getComponent(SupplyDeliveryComponent.class)
                .map(SupplyDeliveryComponent::hasDelivery)
                .orElse(false);

        boolean availableScavenging =
                age >= 13
                && !pendingDelivery
                && (shortage || activeTrip);

        boolean groupSupplyRunner = home != null && human.getComponent(FactionComponent.class)
                .map(group -> group.getShelterId() == home.getId() && group.getSupplyRunnerId() == human.getId())
                .orElse(false);

        actions.add(availableScavenging
                ? available(
                        SurvivorAction.SCAVENGE,
                        supplyUtility + (activeTrip ? 15 : 0) + (groupSupplyRunner ? 16 : 0),
                        harvestShortage ? String.format(
                                java.util.Locale.ROOT, "Food short by %d before the harvest in %.1f days.",
                                forecast.shortfall(), forecast.daysUntilHarvest()
                        ) : String.format(
                                java.util.Locale.ROOT,
                                "Food %.1f days, water %.1f days; target %.1f days.",
                                supplies.foodDays(),
                                supplies.waterDays(),
                                supplies.desiredDays()
                        )
                )
                : unavailable(
                        SurvivorAction.SCAVENGE,
                        "Supplies sufficient or delivery pending."
                ));

        actions.add(age >= 16 && insideShelter
                ? available(
                        SurvivorAction.BARRICADE,
                        15
                        + danger * 0.35
                        + cautiousness * 20
                        - fatigue * 0.25,
                        "Improve shelter protection."
                )
                : unavailable(
                        SurvivorAction.BARRICADE,
                        "Requires an adult at a shelter."
                ));

        FamilySearchComponent.Lead familyLead = human.getComponent(FamilySearchComponent.class)
                .map(FamilySearchComponent::getLead).orElse(null);

        actions.add(familyLead != null && age >= 13 && fatigue < 80 && stamina > 15
                ? available(
                        SurvivorAction.FIND_FAMILY,
                        32 + 25 * familyLead.affinity()
                                + 24 * personality(human, PersonalityAttribute.LOYALTY)
                                + 8 * courage - 0.30 * Math.max(hunger, thirst)
                                - 0.20 * fatigue - 0.4 * danger,
                        "Check a known location for relative #" + familyLead.relativeId() + "."
                )
                : unavailable(
                        SurvivorAction.FIND_FAMILY,
                        "No viable family lead or too exhausted to search."
                ));

        actions.add(unavailable(
                SurvivorAction.SHARE_RESOURCES,
                "Resource sharing not installed."
        ));

        actions.add(treatment != null && age >= 13 && danger < 40
                ? available(
                        SurvivorAction.TREAT_INJURY,
                        (treatment == ResourceType.ANTIBIOTICS ? 92 : 84)
                                - danger * 0.5 - Math.max(hunger, thirst) * 0.25,
                        "Use medical supplies to treat a wound or complication."
                )
                : unavailable(
                        SurvivorAction.TREAT_INJURY,
                        "Requires a wound, suitable medical supplies, and a safe place."
                ));

        boolean precaution = human.getComponent(BiteIsolationComponent.class)
                .map(state -> state.canAttempt(time)).orElse(false);
        double empathy = personality(human, PersonalityAttribute.EMPATHY);
        double selfishness = personality(human, PersonalityAttribute.SELFISHNESS);

        actions.add(precaution && age >= 13 && hunger < 85 && thirst < 85
                ? available(
                        SurvivorAction.ISOLATE,
                        47 + 28 * empathy + 20 * cautiousness - 22 * selfishness
                                - 0.25 * Math.max(hunger, thirst) - 0.25 * fatigue - 0.3 * danger,
                        "Keep away from others after a bite."
                )
                : unavailable(SurvivorAction.ISOLATE, "No viable bite precaution."));

        actions.add(unavailable(
                SurvivorAction.TRADE,
                "Local barter is handled during social encounters."
        ));

        actions.add(unavailable(
                SurvivorAction.COOPERATE,
                "Group coordination not installed."
        ));

        var farmWork = insideShelter && age >= 13 && fatigue < 75 && hunger < 80 && thirst < 80
                ? Farming.select(world, human, time, supplies.foodDays()) : null;
        actions.add(farmWork != null
                ? available(
                        SurvivorAction.FARM,
                        (farmWork.task() == Farming.Task.HARVEST ? 78 : 65) + discipline * 15
                                - danger * 0.35 - fatigue * 0.25,
                        farmWork.task() == Farming.Task.HARVEST
                                ? "The shelter's crop is ready."
                                : "Plant before the shelter's food runs short."
                )
                : unavailable(SurvivorAction.FARM, "No viable work at the shelter's farm."));

        var exit = EvacuationSystem.chooseExit(world, human, time);
        actions.add(exit != null && fatigue < 80 && hunger < 85 && thirst < 85
                ? available(SurvivorAction.EVACUATE, 77 + cautiousness * 15 - fatigue * 0.20,
                        "Leave through the " + exit.name() + " after losing a safe place to stay.")
                : unavailable(SurvivorAction.EVACUATE,
                        "Needs a reachable exit and enough strength to leave a threatened home."));

        actions.add(available(
                SurvivorAction.IDLE,
                5 + courage * 2,
                "No urgent objective."
        ));

        applyPsychologicalPressure(actions, human);

        actions.sort(
                Comparator.comparingDouble(
                        ActionEvaluation::utility
                ).reversed()
        );

        ActionEvaluation selected = DecisionPolicy.select(
                actions, decision, time
        );

        decision.update(
                actions,
                selected,
                time,
                DecisionPolicy.commitment(
                        selected.action()
                )
        );

        return decision;
    }

    private ActionEvaluation available(
            SurvivorAction action,
            double utility,
            String reason
    ) {

        return ActionEvaluation.available(
                action, utility, reason
        );
    }

    private ActionEvaluation unavailable(
            SurvivorAction action,
            String reason
    ) {

        return ActionEvaluation.unavailable(
                action, reason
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

    private boolean inside(
            WorldState world,
            PositionComponent position,
            long buildingId
    ) {

        Entity building = world.getEntity(buildingId)
                .orElse(null);

        if (building == null) {

            return false;
        }

        PositionComponent origin = building
                .getComponent(PositionComponent.class)
                .orElse(null);

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElse(null);

        if (origin == null || structure == null) {

            return false;
        }

        return position.x() >= origin.x()
                && position.x()
                        < origin.x() + structure.width()
                && position.y() >= origin.y()
                && position.y()
                        < origin.y() + structure.height();
    }

    private void applyPsychologicalPressure(
            List<ActionEvaluation> actions,
            Entity human
    ) {

        PsychologyComponent psychology = human
                .getComponent(PsychologyComponent.class)
                .orElse(null);

        if (psychology == null) {
            return;
        }

        double panic = psychology.getPanic();
        double stress = psychology.getStress();

        for (int i = 0; i < actions.size(); i++) {

            ActionEvaluation action = actions.get(i);

            if (!action.available()) {
                continue;
            }

            double adjustment = switch (action.action()) {

                case SCAVENGE ->
                        -panic * 0.45 - stress * 0.10;

                case BARRICADE ->
                        -panic * 0.25;

                case RETURN_HOME, SEEK_SHELTER ->
                        panic * 0.30;

                case REST ->
                        stress * 0.10;

                default -> 0;
            };

            if (Math.abs(adjustment) < 0.1) {
                continue;
            }

            actions.set(
                    i,
                    ActionEvaluation.available(
                            action.action(),
                            action.utility() + adjustment,
                            action.reason()
                            + String.format(
                                    java.util.Locale.ROOT,
                                    " Psychology: %+.1f.",
                                    adjustment
                            )
                    )
            );
        }
    }
}
