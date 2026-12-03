package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.navigation.Pathfinder;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.residence.ResidenceSystem;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.spatial.SpatialIndex;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ShelterSeekingSystem {

    private static final double OBSERVATION_RADIUS = 150;

    private static final long RETRY_INTERVAL = 120;

    private static final long REJECTION_DURATION = 1800;

    private static final int MAX_ROUTE_ATTEMPTS = 4;

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    private final Pathfinder pathfinder = new Pathfinder();
    private final SpatialIndex occupants = new SpatialIndex(50);
    private final List<Entity> buildings = new ArrayList<>();
    private boolean indexedDecisionBatch;

    private record Candidate(
            Entity building,
            double x,
            double y,
            double score
    ) {
    }

    public boolean update(WorldState world, Entity human, long time) {
        beginDecisionBatch();
        return updateInDecisionBatch(world, human, time);
    }

    void beginDecisionBatch() {
        indexedDecisionBatch = false;
    }

    boolean updateInDecisionBatch(WorldState world, Entity human, long time) {
        HumanComponent identity = human
                .getComponent(HumanComponent.class)
                .orElse(null);

        PositionComponent position = human
                .getComponent(PositionComponent.class)
                .orElse(null);

        if (identity == null
                || identity.age() < 3
                || position == null
                || !human.hasComponent(ResidenceComponent.class)
                || !human.hasComponent(MovementComponent.class)
                || !human.hasComponent(NavigationComponent.class)) {

            return false;
        }

        ShelterSeekingComponent task = human
                .getComponent(ShelterSeekingComponent.class)
                .orElseGet(() -> {

                    var created = new ShelterSeekingComponent();

                    human.addComponent(created);

                    return created;
                });

        if (isEmergency(human)) {

            task.clear();

            return false;
        }

        visibility.initialize(world);

        task.forgetExpired(time);

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        if (task.hasTarget()) {

            return continueJourney(
                    world, human, task, position, threat, time
            );
        }

        if (time < task.getNextDecisionTime()) {
            return false;
        }

        List<Candidate> candidates = findCandidates(
                world, human, task, position, threat, time
        );

        int attempts = 0;

        for (Candidate candidate : candidates) {

            if (attempts++ >= MAX_ROUTE_ATTEMPTS) {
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

                task.reject(
                        candidate.building().getId(),
                        time + RETRY_INTERVAL
                );

                continue;
            }

            task.begin(
                    candidate.building().getId(),
                    time
            );

            setActivity(
                    human,
                    ActivityType.SEEKING_SHELTER
            );

            return true;
        }

        task.defer(time + RETRY_INTERVAL);

        return false;
    }

    private List<Candidate> findCandidates(
            WorldState world,
            Entity human,
            ShelterSeekingComponent task,
            PositionComponent position,
            ThreatComponent threat,
            long time
    ) {

        List<Candidate> candidates = new ArrayList<>();

        indexDecisionBatch(world);

        BuildingKnowledgeComponent knowledge = human
                .getComponent(BuildingKnowledgeComponent.class)
                .orElse(null);

        ResidenceComponent residence = human
                .getComponent(ResidenceComponent.class)
                .orElseThrow();

        double sociability = human
                .getComponent(PersonalityComponent.class)
                .map(p -> p.get(
                        PersonalityAttribute.SOCIABILITY
                ))
                .orElse(0.5);

        boolean loner = human
                .getComponent(TraitComponent.class)
                .map(traits -> traits.hasTrait("loner"))
                .orElse(false);

        if (loner) {
            sociability *= 0.2;
        }

        for (Entity entity : buildings) {

            BuildingComponent building = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            PositionComponent origin = entity
                    .getComponent(PositionComponent.class)
                    .orElse(null);

            if (building == null
                    || origin == null
                    || !entity.hasComponent(
                            BuildingOccupancyComponent.class
                    )
                    || !task.canConsider(
                            entity.getId(), time
                    )) {

                continue;
            }

            double x = origin.x() + building.width() / 2;
            double y = origin.y() + building.height() / 2;

            double distance = Math.hypot(
                    x - position.x(),
                    y - position.y()
            );

            boolean home = residence
                    .getPreferredShelterId()
                    .orElse(-1) == entity.getId();

            boolean known = home
                    || (knowledge != null
                    && knowledge.knows(entity.getId()));

            boolean nearby =
                    distance <= OBSERVATION_RADIUS;

            if (!known && !nearby) {
                continue;
            }

            if (threat != null
                    && overlapsDanger(
                            entity, threat, time
                    )) {

                continue;
            }

            // Only inspect current condition and visible
            // occupants for locally observable buildings.
            double integrity = nearby
                    ? entity.getComponent(
                            StructuralIntegrityComponent.class
                    )
                    .map(
                            StructuralIntegrityComponent::getIntegrity
                    )
                    .orElse(0.0)
                    : 70.0;

            if (integrity < 40) {
                continue;
            }

            int visibleOccupants = 0;
            int family = 0;

            if (nearby) {

                for (Entity other : occupants.findInRectangle(
                        origin.x(), origin.y(),
                        origin.x() + building.width(), origin.y() + building.height()
                )) {

                    if (other.getId() == human.getId()) {
                        continue;
                    }

                    boolean alive = other
                            .getComponent(HealthComponent.class)
                            .map(HealthComponent::isAlive)
                            .orElse(false);

                    if (!alive || !visibility.canSee(human, other)) {

                        continue;
                    }

                    visibleOccupants++;

                    boolean sameHousehold = human
                            .getComponent(HouseholdComponent.class)
                            .flatMap(own ->
                                    other.getComponent(
                                            HouseholdComponent.class
                                    )
                                    .map(theirs ->
                                            own.householdId()
                                            == theirs.householdId()
                                    ))
                            .orElse(false);

                    if (sameHousehold) {
                        family++;
                    }
                }
            }

            boolean residential =
                    building.templateId().contains("house")
                    || building.templateId().contains("apartment")
                    || building.templateId().contains("farm");

            double socialScore =
                    Math.min(visibleOccupants, 4)
                            * (sociability - 0.25)
                            * 14;

            double score =
                    50
                    + integrity * 0.25
                    + (residential ? 15 : 0)
                    + (known ? 10 : 0)
                    + (home ? 25 : 0)
                    + socialScore
                    + Math.min(family, 3) * 25
                    - distance * 0.25
                    - Math.max(0, visibleOccupants - 5) * 8;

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

        return candidates;
    }

    private void indexDecisionBatch(WorldState world) {
        if (indexedDecisionBatch) {
            return;
        }

        // Movement runs after the survivor decisions, so all candidates in the
        // batch can use the same positions. Check health and visibility when scoring.
        occupants.clear();
        buildings.clear();
        for (Entity entity : world.getEntities()) {
            if (entity.hasComponent(BuildingComponent.class)) {
                buildings.add(entity);
            }
            if (entity.hasComponent(HealthComponent.class)) {
                occupants.insert(entity);
            }
        }
        indexedDecisionBatch = true;
    }

    private boolean continueJourney(
            WorldState world,
            Entity human,
            ShelterSeekingComponent task,
            PositionComponent position,
            ThreatComponent threat,
            long time
    ) {

        long targetId = task.getTargetBuildingId();

        Entity building = world
                .getEntity(targetId)
                .orElse(null);

        if (building == null
                || (threat != null
                && overlapsDanger(building, threat, time))) {

            reject(human, task, targetId, time);

            return false;
        }

        if (!inside(position, building)) {

            MovementComponent movement = human
                    .getComponent(MovementComponent.class)
                    .orElseThrow();

            if (!movement.hasDestination()) {

                reject(human, task, targetId, time);

                return false;
            }

            setActivity(
                    human, ActivityType.SEEKING_SHELTER
            );

            return true;
        }

        // Register occupancy only after physical arrival.
        ResidenceSystem residences =
                new ResidenceSystem(world);

        var result = residences.assignTemporaryShelter(
                human.getId(),
                targetId
        );

        if (!result.name().equals("SUCCESS")) {

            reject(human, task, targetId, time);

            return false;
        }

        task.clear();

        stop(human);

        if (threat != null) {
            threat.resumeNormal();
        }

        human.getComponent(BuildingKnowledgeComponent.class)
                .ifPresent(knowledge ->
                        knowledge.learn(targetId));

        setActivity(
                human, ActivityType.RECREATION
        );

        return true;
    }

    private boolean overlapsDanger(
            Entity building,
            ThreatComponent threat,
            long time
    ) {

        PositionComponent origin = building
                .getComponent(PositionComponent.class)
                .orElseThrow();

        BuildingComponent structure = building
                .getComponent(BuildingComponent.class)
                .orElseThrow();

        for (var memory : threat.getMemories()) {

            if (time - memory.observedTime()
                    >= ThreatComponent.MEMORY_DURATION) {

                continue;
            }

            double x = Math.max(
                    origin.x(),
                    Math.min(
                            memory.x(),
                            origin.x() + structure.width()
                    )
            );

            double y = Math.max(
                    origin.y(),
                    Math.min(
                            memory.y(),
                            origin.y() + structure.height()
                    )
            );

            if (Math.hypot(
                    x - memory.x(),
                    y - memory.y()
            ) < ThreatComponent.DANGER_RADIUS) {

                return true;
            }
        }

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

            double initialSafety =
                    threat.distanceToDanger(
                            position.x(),
                            position.y(),
                            time
                    );

            double minimumSafety = Math.min(
                    initialSafety,
                    ThreatComponent.DANGER_RADIUS
            );

            for (GridPoint point : path) {

                if (point.equals(start)) {
                    continue;
                }

                double px = (point.x() + 0.5)
                        * map.getTileSize();

                double py = (point.y() + 0.5)
                        * map.getTileSize();

                if (threat.distanceToDanger(
                        px, py, time
                ) < minimumSafety) {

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
                && position.x() <
                        origin.x() + structure.width()
                && position.y() >= origin.y()
                && position.y() <
                        origin.y() + structure.height();
    }

    private boolean isEmergency(Entity human) {

        return human.getComponent(ThreatComponent.class)
                    .map(ThreatComponent::isActivelyFleeing)
                    .orElse(false)
                || human.getComponent(CombatComponent.class)
                    .map(CombatComponent::isFighting)
                    .orElse(false);
    }

    private void reject(
            Entity human,
            ShelterSeekingComponent task,
            long buildingId,
            long time
    ) {

        task.reject(
                buildingId,
                time + REJECTION_DURATION
        );

        stop(human);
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

                    component.setCurrentActivity(activity);
                    component.setIntendedActivity(activity);
                });
    }

    private void stop(Entity human) {

        human.getComponent(MovementComponent.class)
                .ifPresent(MovementComponent::clearDestination);

        human.getComponent(NavigationComponent.class)
                .ifPresent(NavigationComponent::clear);
    }
}
