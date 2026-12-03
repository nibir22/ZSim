package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.defense.BarricadeLevel;
import com.zsim.core.stamina.StaminaModel;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.navigation.Pathfinder;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import com.zsim.core.survival.CarryingCapacity;
import com.zsim.core.survival.Farming;
import com.zsim.core.survival.MedicalCare;
import com.zsim.core.survival.SupplyAssessment;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ScavengingSystem {

    private static final double NEED_THRESHOLD = 45;

    private static final double INITIAL_KNOWLEDGE_RADIUS = 1500;
    private static final double OBSERVATION_RADIUS = 80;

    private static final long SEARCH_DURATION = 120;
    private static final long FAILED_SEARCH_COOLDOWN = 6 * 3600L;
    private static final long RETRY_INTERVAL = 300;

    private final Pathfinder pathfinder = new Pathfinder();

    private record Candidate(
            Entity building,
            double x,
            double y,
            double score
    ) {
    }

    public boolean update(
            WorldState world,
            Entity human,
            long time
    ) {

        ScavengingComponent task = human
                .getComponent(ScavengingComponent.class)
                .orElseGet(() -> {
                    var created = new ScavengingComponent();
                    human.addComponent(created);
                    return created;
                });

        if (isEmergency(human)) {

            task.cancel();

            // Do not clear the escape or combat movement.
            return false;
        }

        HumanComponent identity = human
                .getComponent(HumanComponent.class)
                .orElse(null);

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        InventoryComponent inventory = human
                .getComponent(InventoryComponent.class)
                .orElse(null);

        NeedsComponent needs = human
                .getComponent(NeedsComponent.class)
                .orElse(null);

        if (identity == null
                || identity.age() < 13
                || position == null
                || inventory == null
                || needs == null
                || !human.hasComponent(ActivityComponent.class)
                || !human.hasComponent(MovementComponent.class)
                || !human.hasComponent(NavigationComponent.class)) {

            return false;
        }

        BuildingKnowledgeComponent knowledge = human
                .getComponent(BuildingKnowledgeComponent.class)
                .orElse(null);

        boolean initialize = knowledge == null;

        if (initialize) {

            knowledge = new BuildingKnowledgeComponent();

            human.addComponent(knowledge);
        }

        learnBuildings(
                world, human, knowledge, position, initialize
        );

        knowledge.forgetExpiredFailures(time);

        boolean constructionTrip = task.isActive()
                && task.getResource() != ResourceType.FOOD
                && task.getResource() != ResourceType.WATER;

        if (constructionTrip) {

            boolean urgentWater =
                    needs.getThirst() >= 65
                    && inventory.getAmount(ResourceType.WATER) == 0;

            boolean urgentFood =
                    needs.getHunger() >= 65
                    && inventory.getAmount(ResourceType.FOOD) == 0;

            if (urgentWater || urgentFood) {

                task.cancel();

                stop(human);
            }
        }

        if (task.isActive()) {

            if (CarryingCapacity.unitsThatFit(human, inventory, task.getResource()) == 0) {
                task.cancel();
                stop(human);
                return false;
            }

            boolean basicResource =
                    task.getResource() == ResourceType.FOOD
                    || task.getResource() == ResourceType.WATER;

            // Do not cancel a supply trip merely because
            // the survivor already carries some resources.
            if (!basicResource
                    && inventory.getAmount(task.getResource())
                        >= wantedAmount(task.getResource())) {

                task.cancel();
                stop(human);

                return false;
            }

            return continueSearch(
                    world, human, task, knowledge, time
            );
        }

        if (time < task.getRetryAfter()) {
            return false;
        }

        ResourceType resource = selectResource(
                world, human, inventory, needs, position, time
        );

        if (resource == null) {
            return false;
        }

        return selectDestination(
                world, human, task, knowledge,
                position, resource, time
        );
    }

    public boolean hasSupplyObjective(
            WorldState world,
            Entity human,
            long time
    ) {

        ScavengingComponent task = human
                .getComponent(ScavengingComponent.class)
                .orElse(null);

        if (task != null && task.isActive()) {
            return true;
        }

        if (task != null && time < task.getRetryAfter()) {
            return false;
        }

        NeedsComponent needs = human
                .getComponent(NeedsComponent.class)
                .orElse(null);

        InventoryComponent inventory = human
                .getComponent(InventoryComponent.class)
                .orElse(null);

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        int age = human.getComponent(HumanComponent.class)
                .map(HumanComponent::age)
                .orElse(0);

        return age >= 13
                && needs != null
                && inventory != null
                && position != null
                && selectResource(
                        world, human, inventory, needs, position, time
                ) != null;
    }

    private ResourceType selectResource(
            WorldState world,
            Entity human,
            InventoryComponent inventory,
            NeedsComponent needs,
            PositionComponent position,
            long time
    ) {

        var assessment = SupplyAssessment.assess(
                world, human
        );

        int freeGrams = CarryingCapacity.availableGrams(human, inventory);
        boolean canCarryFood = freeGrams >= CarryingCapacity.gramsPerUnit(ResourceType.FOOD);
        boolean canCarryWater = freeGrams >= CarryingCapacity.gramsPerUnit(ResourceType.WATER);

        boolean urgentFood =
                canCarryFood && needs.getHunger() >= 65
                && inventory.getAmount(ResourceType.FOOD) == 0
                && !hasLocalHouseholdSupply(
                        world, human, position, ResourceType.FOOD
                );

        boolean urgentWater =
                canCarryWater && needs.getThirst() >= 65
                && inventory.getAmount(ResourceType.WATER) == 0
                && !hasLocalHouseholdSupply(
                        world, human, position, ResourceType.WATER
                );

        if (urgentFood || urgentWater) {

            if (urgentWater && (!urgentFood
                    || needs.getThirst() * 1.25
                        >= needs.getHunger())) {

                return ResourceType.WATER;
            }

            return ResourceType.FOOD;
        }

        if (needs.getFatigue() >= 70
                || StaminaModel.fraction(human) < 0.30) {

            return null;
        }

        ResourceType neededMedicalSupply = MedicalCare.missingSupply(
                human, human.getComponent(HealthComponent.class).orElse(null), inventory
        );
        if (neededMedicalSupply != null) {
            return neededMedicalSupply;
        }

        Entity shelter = SupplyAssessment.shelter(
                world, human
        );

        boolean atShelter = shelter != null
                && inside(position, shelter);

        if (SupplyAssessment.needsWaterTreatmentSupplies(human, shelter)) {
            return ResourceType.DISINFECTANT;
        }

        // Start planned stockpiling from the shelter.
        // Away from home, only collect essential supplies.
        Farming.Forecast forecast = atShelter ? Farming.forecast(shelter, time, assessment.occupants(),
                assessment.storedFood() + assessment.personalFood()) : null;
        boolean harvestShortage = forecast != null && forecast.shortfall() > 0;
        boolean needsFood =
                canCarryFood && (assessment.foodDeficit() > 0 || harvestShortage)
                && (atShelter
                    || inventory.getAmount(ResourceType.FOOD) == 0)
                && inventory.getAmount(ResourceType.FOOD) < 12;

        boolean needsWater =
                canCarryWater && assessment.waterDeficit() > 0
                && (atShelter
                    || inventory.getAmount(ResourceType.WATER) == 0)
                && inventory.getAmount(ResourceType.WATER) < 16;

        if (needsFood && needsWater) {

            double foodPressure = harvestShortage
                    ? Math.max(forecast.shortagePressure(), assessment.foodPressure()) : assessment.foodPressure();
            return assessment.waterPressure() * 1.10
                    >= foodPressure
                    ? ResourceType.WATER
                    : ResourceType.FOOD;
        }

        if (needsWater) {
            return ResourceType.WATER;
        }

        if (needsFood) {
            return ResourceType.FOOD;
        }

        ResourceType generator = SupplyAssessment.missingGeneratorSupply(human, shelter);
        if (generator != null) {
            return generator;
        }

        ResourceType construction = selectConstructionResource(
                world, human, inventory, needs, position
        );
        return construction != null && freeGrams >= CarryingCapacity.gramsPerUnit(construction)
                ? construction : null;
    }

    private ResourceType selectConstructionResource(
            WorldState world,
            Entity human,
            InventoryComponent inventory,
            NeedsComponent needs,
            PositionComponent position
    ) {

        if (needs.getHunger() >= 45
                || needs.getThirst() >= 45
                || needs.getFatigue() >= 55
                || StaminaModel.fraction(human) < 0.65
                || human.getComponent(HumanComponent.class)
                        .map(HumanComponent::age)
                        .orElse(0) < 16) {

            return null;
        }

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElse(null);

        if (residence == null) {
            return null;
        }

        Entity shelter = world
                .getEntity(
                        residence.getPreferredShelterId()
                                .orElse(-1)
                )
                .orElse(null);

        if (shelter == null || !inside(position, shelter)) {
            return null;
        }

        FortificationComponent defense = shelter
                .getComponent(FortificationComponent.class)
                .orElse(null);

        if (defense == null) {
            return null;
        }

        BarricadeLevel current = defense.getLevel();

        boolean damaged = defense.getDurability()
                < defense.getMaximumDurability() * 0.5;

        BarricadeLevel desired =
                damaged ? current : current.next();

        if (current == BarricadeLevel.HEAVY && !damaged) {
            return null;
        }

        double skill = human
                .getComponent(SkillComponent.class)
                .map(skills -> Math.max(
                        skills.getLevel(
                                com.zsim.core.skills.SkillType.CONSTRUCTION
                        ),
                        skills.getLevel(
                                com.zsim.core.skills.SkillType.CARPENTRY
                        )
                ))
                .orElse(0.0);

        if (skill < desired.getRequiredSkill()) {
            return null;
        }

        int requiredWood = desired.getWood();

        if (desired == BarricadeLevel.IMPROVISED
                && !defense.hasImprovisedMaterials()) {

            requiredWood = 2;
        }

        if (combinedAmount(
                inventory, shelter, ResourceType.TOOLS
        ) < desired.getTools()) {

            return ResourceType.TOOLS;
        }

        if (combinedAmount(
                inventory, shelter, ResourceType.WOOD
        ) < requiredWood) {

            return ResourceType.WOOD;
        }

        if (combinedAmount(
                inventory, shelter, ResourceType.METAL
        ) < desired.getMetal()) {

            return ResourceType.METAL;
        }

        return null;
    }

    private int combinedAmount(
            InventoryComponent personal,
            Entity building,
            ResourceType resource
    ) {

        return personal.getAmount(resource)
                + building.getComponent(InventoryComponent.class)
                        .map(inventory ->
                                inventory.getAmount(resource))
                        .orElse(0);
    }

    private int wantedAmount(ResourceType resource) {

        return switch (resource) {

            case FOOD -> 12;
            case WATER -> 16;
            case WOOD -> 16;
            case METAL -> 10;
            case TOOLS, SPARE_PARTS -> 2;
            case DIESEL -> 4;

            default -> 1;
        };
    }

    private boolean hasLocalHouseholdSupply(
            WorldState world,
            Entity human,
            PositionComponent position,
            ResourceType resource
    ) {

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElse(null);

        if (residence == null) {
            return false;
        }

        var id = residence.getPreferredShelterId();

        if (id.isEmpty()) {
            return false;
        }

        Entity building = world
                .getEntity(id.getAsLong())
                .orElse(null);

        return building != null
                && inside(position, building)
                && building.getComponent(InventoryComponent.class)
                    .map(inventory ->
                            inventory.getAmount(resource) > 0)
                    .orElse(false);
    }

    private void learnBuildings(
            WorldState world,
            Entity human,
            BuildingKnowledgeComponent knowledge,
            PositionComponent position,
            boolean initialize
    ) {

        human.getComponent(ResidenceComponent.class)
                .ifPresent(residence -> {

                    knowledge.learn(
                            residence.getOriginalBuildingId()
                    );

                    residence.getCurrentBuildingId()
                            .ifPresent(knowledge::learn);

                    residence.getTemporaryShelterId()
                            .ifPresent(knowledge::learn);
                });

        human.getComponent(OccupationComponent.class)
                .ifPresent(occupation ->
                        occupation.getWorkplaceId()
                                .ifPresent(knowledge::learn));

        for (Entity entity : world.getEntities()) {

            BuildingComponent building = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            PositionComponent origin = entity
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (building == null || origin == null) {
                continue;
            }

            double x = origin.x() + building.width() / 2;
            double y = origin.y() + building.height() / 2;

            double distance = Math.hypot(
                    x - position.x(),
                    y - position.y()
            );

            String template = building.templateId()
                    .toLowerCase(java.util.Locale.ROOT);

            boolean commercialLandmark =
                    template.contains("supermarket")
                    || template.contains("warehouse")
                    || template.contains("pharmacy")
                    || template.contains("hospital")
                    || template.contains("hardware")
                    || template.contains("gas_station")
                    || template.contains("workshop");

            boolean familiarLandmark =
                    initialize
                    && (
                        commercialLandmark
                            && distance <= INITIAL_KNOWLEDGE_RADIUS
                        || !template.startsWith("house")
                            && distance <= 350
                    );

            if (familiarLandmark
                    || distance <= OBSERVATION_RADIUS) {

                knowledge.learn(entity.getId());
            }
        }
    }

    private boolean selectDestination(
            WorldState world,
            Entity human,
            ScavengingComponent task,
            BuildingKnowledgeComponent knowledge,
            PositionComponent position,
            ResourceType resource,
            long time
    ) {

        List<Candidate> candidates = new ArrayList<>();

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        for (long id : knowledge.getKnownBuildings()) {

            if (!knowledge.canSearch(id, resource, time)) {
                continue;
            }

            Entity entity = world.getEntity(id).orElse(null);

            if (entity == null) {
                continue;
            }

            BuildingComponent building = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            PositionComponent origin = entity
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (building == null || origin == null) {
                continue;
            }

            BuildingKnowledgeComponent.SupplySighting sighting = knowledge.freshSupply(id, resource, time);
            double likelihood = expectedSupply(building.templateId(), resource);
            if (sighting != null) {
                if (sighting.amount() == 0) {
                    continue;
                }
                likelihood = sighting.firsthand() ? 1.0 : 0.85;
            }

            if (likelihood <= 0) {
                continue;
            }

            double x = origin.x() + building.width() / 2;
            double y = origin.y() + building.height() / 2;

            if (threat != null
                    && threat.isDangerous(x, y, time)) {

                continue;
            }

            double distance = Math.hypot(
                    x - position.x(),
                    y - position.y()
            );

            Entity shelter = SupplyAssessment.shelter(
                    world, human
            );

            if (shelter != null
                    && shelter.getId() == entity.getId()) {

                continue;
            }

            boolean commercial =
                    building.templateId().contains("supermarket")
                    || building.templateId().contains("warehouse");

            double commercialPreference =
                    commercial ? 1.8 : 1.0;

            double score = likelihood
                    * commercialPreference
                    / (1 + distance / 350.0);

            candidates.add(
                    new Candidate(entity, x, y, score)
            );
        }

        candidates.sort(
                Comparator.comparingDouble(Candidate::score)
                        .reversed()
                        .thenComparingLong(
                                c -> c.building().getId()
                        )
        );

        // Limit expensive pathfinding attempts per decision.
        int attempts = 0;

        for (Candidate candidate : candidates) {

            if (attempts++ >= 3) {
                break;
            }

            if (!assignRoute(
                    world,
                    human,
                    position,
                    candidate.x(),
                    candidate.y(),
                    threat,
                    time
            )) {

                knowledge.rememberFailure(
                        candidate.building().getId(),
                        resource,
                        time + RETRY_INTERVAL
                );

                continue;
            }

            task.begin(
                    candidate.building().getId(),
                    resource
            );

            setActivity(
                    human, ActivityType.SEEKING_SUPPLIES
            );

            return true;
        }

        task.defer(time + RETRY_INTERVAL);

        return false;
    }

    private double expectedSupply(
            String template,
            ResourceType resource
    ) {

        String id = template.toLowerCase(
                java.util.Locale.ROOT
        );

        if (MedicalCare.isWoundTreatment(resource)) {
            if (id.contains("hospital") || id.contains("pharmacy") || id.contains("clinic")) {
                return 1.0;
            }
            return id.contains("house") || id.contains("apartment") ? 0.25 : 0;
        }

        if (resource == ResourceType.DIESEL) {
            if (id.contains("gas_station") || id.contains("warehouse")) {
                return 1.0;
            }
            return id.contains("farm") || id.contains("workshop") || id.contains("gun_shop")
                    || id.contains("hospital") ? 0.65 : 0;
        }

        if (resource == ResourceType.SPARE_PARTS) {
            if (id.contains("workshop") || id.contains("hardware")) {
                return 1.0;
            }
            return id.contains("warehouse") || id.contains("farm") || id.contains("gun_shop")
                    || id.contains("hospital") ? 0.65 : 0;
        }

        if (resource == ResourceType.WOOD
                || resource == ResourceType.METAL
                || resource == ResourceType.TOOLS) {

            if (id.contains("hardware")
                    || id.contains("workshop")) {

                return 1.0;
            }

            if (id.contains("warehouse")) {
                return 0.8;
            }

            if (id.contains("farm")) {
                return 0.6;
            }

            if (id.contains("house")) {
                return 0.25;
            }

            return 0;
        }

        if (id.contains("supermarket")
                || id.contains("warehouse")) {

            return 1.0;
        }

        if (id.contains("farm")
                || id.contains("restaurant")) {

            return 0.85;
        }

        if (id.contains("gas_station")) {
            return 0.7;
        }

        if (id.contains("hospital")) {
            return 0.6;
        }

        if (id.contains("house")
                || id.contains("apartment")) {

            return 0.45;
        }

        if (id.contains("police")
                && resource == ResourceType.FOOD) {

            return 0.25;
        }

        return 0;
    }

    private boolean continueSearch(
            WorldState world,
            Entity human,
            ScavengingComponent task,
            BuildingKnowledgeComponent knowledge,
            long time
    ) {

        Entity building = world
                .getEntity(task.getTargetBuildingId())
                .orElse(null);

        if (building == null) {

            fail(human, task, knowledge, time);

            return false;
        }

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElseThrow();

        PositionComponent origin = building
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        double x = origin.x() + structure.width() / 2;
        double y = origin.y() + structure.height() / 2;

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        if (threat != null
                && threat.isDangerous(x, y, time)) {

            fail(human, task, knowledge, time);

            return false;
        }

        if (!inside(position, building)) {

            MovementComponent movement = human
                    .getComponent(MovementComponent.class)
                    .orElseThrow();

            if (!movement.hasDestination()) {

                // An absent destination before arrival
                // indicates a failed or interrupted route.
                fail(human, task, knowledge, time);

                return false;
            }

            setActivity(
                    human, ActivityType.SEEKING_SUPPLIES
            );

            return true;
        }

        stop(human);

        // Physical arrival allows the survivor to
        // discover the actual building condition.
        boolean usable = building
                .getComponent(StructuralIntegrityComponent.class)
                .map(integrity ->
                        integrity.getIntegrity() >= 40)
                .orElse(false);

        if (!usable) {

            fail(human, task, knowledge, time);

            return false;
        }

        setActivity(human, ActivityType.SCAVENGING);

        if (task.getSearchCompleteTime() < 0) {

            task.beginSearch(time + SEARCH_DURATION);

            return true;
        }

        if (time < task.getSearchCompleteTime()) {
            return true;
        }

        InventoryComponent source = building
                .getComponent(InventoryComponent.class)
                .orElse(null);

        InventoryComponent personal = human
                .getComponent(InventoryComponent.class)
                .orElseThrow();

        ResourceType resource = task.getResource();

        int wanted = wantedAmount(resource);

        int collected = source == null
                ? 0
                : source.remove(
                        resource,
                        Math.min(
                                Math.max(0, wanted - personal.getAmount(resource)),
                                CarryingCapacity.unitsThatFit(human, personal, resource)
                        )
                );

        knowledge.observeSupply(building.getId(), resource, source == null ? 0 : source.getAmount(resource), time);
        if (collected > 0) {

            personal.add(resource, collected);

            SupplyDeliveryComponent delivery = human
                    .getComponent(SupplyDeliveryComponent.class)
                    .orElseGet(() -> {

                        var created = new SupplyDeliveryComponent();

                        human.addComponent(created);

                        return created;
                    });

            Entity shelter = SupplyAssessment.shelter(
                    world, human
            );

            delivery.collect(
                    resource,
                    collected,
                    shelter == null || MedicalCare.isWoundTreatment(resource) ? null : shelter.getId()
            );

            System.out.println(
                    "Agent #" + human.getId()
                    + " collected " + collected
                    + " " + resource
                    + " from " + structure.name()
                    + " (#" + building.getId() + ")"
            );

            task.finish(true, time + 60);

        } else {

            fail(human, task, knowledge, time);
        }

        setActivity(human, ActivityType.IDLE);

        return false;
    }

    private boolean assignRoute(
            WorldState world,
            Entity human,
            PositionComponent position,
            double x,
            double y,
            ThreatComponent threat,
            long time
    ) {

        TileMap map = world.getTileMap();
        GridPoint start = toGrid(
                map, position.x(), position.y()
        );

        GridPoint goal = toGrid(map, x, y);

        if (!walkable(map, start)
                || !walkable(map, goal)) {

            return false;
        }

        List<GridPoint> path = start.equals(goal)
                ? List.of()
                : pathfinder.findPath(map, start, goal);

        if (!start.equals(goal) && path.isEmpty() && !world.hasFerryConnection(start, goal)) {
            return false;
        }

        if (threat != null) {

            for (GridPoint point : path) {

                double px = (point.x() + 0.5)
                        * map.getTileSize();

                double py = (point.y() + 0.5)
                        * map.getTileSize();

                if (threat.isDangerous(px, py, time)) {
                    return false;
                }
            }
        }

        NavigationComponent navigation = human
                .getComponent(NavigationComponent.class)
                .orElseThrow();

        navigation.clear();

        if (!path.isEmpty()) {

            navigation.setPath(
                    path.getFirst().equals(start)
                            ? path.subList(1, path.size())
                            : path
            );
        }

        human.getComponent(MovementComponent.class)
                .orElseThrow()
                .setDestination(x, y);

        return true;
    }

    private void fail(
            Entity human,
            ScavengingComponent task,
            BuildingKnowledgeComponent knowledge,
            long time
    ) {

        knowledge.rememberFailure(
                task.getTargetBuildingId(),
                task.getResource(),
                time + FAILED_SEARCH_COOLDOWN
        );

        task.finish(false, time + 60);

        stop(human);
    }

    private boolean isEmergency(Entity human) {

        return human.getComponent(ThreatComponent.class)
                    .map(ThreatComponent::isActivelyFleeing)
                    .orElse(false)
                || human.getComponent(CombatComponent.class)
                    .map(CombatComponent::isFighting)
                    .orElse(false);
    }

    private boolean inside(
            PositionComponent position,
            Entity building
    ) {

        PositionComponent origin = building
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        return position.x() >= origin.x()
                && position.x() < origin.x() + structure.width()
                && position.y() >= origin.y()
                && position.y() < origin.y() + structure.height();
    }

    private boolean walkable(
            TileMap map,
            GridPoint point
    ) {

        return map.isInside(point.x(), point.y())
                && map.getTerrain(point.x(), point.y())
                        .isWalkable();
    }

    private GridPoint toGrid(
            TileMap map,
            double x,
            double y
    ) {

        return new GridPoint(
                (int) Math.floor(x / map.getTileSize()),
                (int) Math.floor(y / map.getTileSize())
        );
    }

    private void setActivity(
            Entity human,
            ActivityType activity
    ) {

        human.getComponent(ActivityComponent.class)
                .ifPresent(component -> {

                    component.setIntendedActivity(activity);
                    component.setCurrentActivity(activity);
                });
    }

    private void stop(Entity human) {

        human.getComponent(MovementComponent.class)
                .ifPresent(MovementComponent::clearDestination);

        human.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);
    }
}
