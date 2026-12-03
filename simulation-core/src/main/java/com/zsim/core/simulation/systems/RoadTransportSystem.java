package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.navigation.NavigationProfile;
import com.zsim.core.navigation.Pathfinder;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.social.Relationship;
import com.zsim.core.sound.SoundEvent;
import com.zsim.core.sound.SoundType;
import com.zsim.core.skills.SkillType;
import com.zsim.core.social.FactionPolicy;
import com.zsim.core.spatial.SpatialIndex;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TerrainType;
import com.zsim.core.world.terrain.TileMap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

public final class RoadTransportSystem {

    private static final double SPEED = 12;
    private static final int PASSENGER_SEATS = 3;
    private static final double BOARDING_RADIUS = 12;
    private static final double PICKUP_RADIUS = 95;
    private static final long PICKUP_TIMEOUT = 180;
    private static final int TRAFFIC_PATIENCE_SECONDS = 180;
    private static final double MIN_TRIP_METERS = 250;
    private static final double LAST_MILE = 170;
    private static final double RANGE_PER_FUEL_UNIT = 1_500;
    private static final double ROADSIDE_SERVICE_RADIUS = 65;
    private static final double REPAIR_SKILL = 40;
    private static final double REPAIR_CONDITION = 45;
    private static final double EPSILON = 0.00001;

    private static final class Trip {
        private final Entity vehicle;
        private final double destinationX;
        private final double destinationY;
        private final List<GridPoint> route;
        private final List<Entity> passengers = new ArrayList<>();
        private int waypoint = 1;
        private int waitingInTraffic;

        Trip(Entity vehicle, MovementComponent movement, List<GridPoint> route) {
            this.vehicle = vehicle;
            destinationX = movement.getDestinationX();
            destinationY = movement.getDestinationY();
            this.route = route;
        }

        boolean matches(MovementComponent movement) {
            return movement.hasDestination() && destinationX == movement.getDestinationX()
                    && destinationY == movement.getDestinationY();
        }
    }

    private record Pickup(Trip trip, long expiresAt) {
    }

    private record RoadExit(GridPoint tile, double distance) {
    }

    private final WorldState world;
    private final TileMap map;
    private final EventChronicle chronicle;
    private final Pathfinder pathfinder = new Pathfinder();
    private final List<Entity> fuelStops = new ArrayList<>();
    private final List<Entity> workshops = new ArrayList<>();
    private final Map<GridPoint, List<Entity>> parked = new HashMap<>();
    private final Set<Entity> reserved = new HashSet<>();
    private final Map<Entity, Pickup> pickups = new LinkedHashMap<>();
    private final Map<GridPoint, Entity> laneOccupants = new HashMap<>();
    private final Map<Entity, Trip> trips = new LinkedHashMap<>();
    private final Map<Long, Entity> ownedCars = new HashMap<>();
    private final Map<Long, Long> nextAttempt = new HashMap<>();
    private final boolean enabled;

    public RoadTransportSystem(WorldState world, EventChronicle chronicle) {
        this.world = world;
        this.map = world.getTileMap();
        this.chronicle = chronicle;
        for (Entity entity : world.getEntities()) {
            if (entity.hasComponent(RoadVehicle.class)) {
                park(entity);
                continue;
            }

            String template = entity.getComponent(BuildingComponent.class).map(BuildingComponent::templateId).orElse("");
            if (template.equals("gas_station")) {
                fuelStops.add(entity);
            } else if (template.equals("mechanic_workshop")) {
                workshops.add(entity);
            }
        }
        enabled = !parked.isEmpty();
        if (enabled) {
            assignCommuterCars();
        }
    }

    private void assignCommuterCars() {
        var residents = new SpatialIndex(PICKUP_RADIUS);
        for (Entity resident : world.getEntities()) {
            if (resident.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(0) >= 18
                    && resident.getComponent(OccupationComponent.class)
                            .map(occupation -> occupation.getWorkplaceId().isPresent()).orElse(false)) {
                residents.insert(resident);
            }
        }

        // World entity order makes competing assignments reproducible.
        for (Entity vehicle : world.getEntities()) {
            if (!vehicle.hasComponent(RoadVehicle.class)) {
                continue;
            }

            PositionComponent car = vehicle.getComponent(PositionComponent.class).orElseThrow();
            GridPoint road = tileAt(car.x(), car.y());
            Entity owner = residents.findNearest(car.x(), car.y(), PICKUP_RADIUS, resident -> {
                if (ownedCars.containsKey(resident.getId())) {
                    return false;
                }

                var occupation = resident.getComponent(OccupationComponent.class).orElseThrow();
                PositionComponent job = world.getEntity(occupation.getWorkplaceId().orElseThrow())
                        .flatMap(site -> site.getComponent(PositionComponent.class)).orElse(null);
                if (job == null || Math.hypot(car.x() - job.x(), car.y() - job.y()) < MIN_TRIP_METERS) {
                    return false;
                }

                PositionComponent home = resident.getComponent(PositionComponent.class).orElseThrow();
                GridPoint tile = tileAt(home.x(), home.y());
                return map.isInside(tile.x(), tile.y())
                        && map.areConnected(tile.x(), tile.y(), road.x(), road.y());
            });

            if (owner != null) {
                ownedCars.put(owner.getId(), vehicle);
            }
        }
    }

    public void update(List<Entity> humans, ZombieBehaviorSystem zombies, long time) {
        if (!enabled) {
            return;
        }

        for (var iterator = trips.entrySet().iterator(); iterator.hasNext();) {
            var entry = iterator.next();
            Entity driver = entry.getKey();
            Trip trip = entry.getValue();
            MovementComponent movement = driver.getComponent(MovementComponent.class).orElseThrow();
            if (!eligible(driver) || !trip.matches(movement)) {
                endTrip(driver, trip);
                iterator.remove();
                continue;
            }

            trip.passengers.removeIf(passenger -> {
                if (followsTrip(passenger, trip)) {
                    return false;
                }
                passenger.removeComponent(RoadPassenger.class);
                return true;
            });
            if (advance(driver, trip, zombies, time)) {
                continue;
            }
            endTrip(driver, trip);
            iterator.remove();
        }

        updatePickups(time);

        if (time % 5 == 0) {
            for (Entity human : humans) {
                tryBoard(human, time);
            }
        }
    }

    private void tryBoard(Entity driver, long time) {
        if (driver.hasComponent(DrivingComponent.class) || driver.hasComponent(RoadPassenger.class)
                || pickups.containsKey(driver)
                || time < nextAttempt.getOrDefault(driver.getId(), 0L)) {
            return;
        }
        PositionComponent position = driver.getComponent(PositionComponent.class).orElse(null);
        MovementComponent movement = driver.getComponent(MovementComponent.class).orElse(null);
        if (position == null || movement == null || !movement.hasDestination()
                || Math.hypot(movement.getDestinationX() - position.x(), movement.getDestinationY() - position.y())
                        < MIN_TRIP_METERS) {
            return;
        }

        if (!eligible(driver) || FactionPolicy.keepsQuietAt(world, driver, position.x(), position.y())) {
            return;
        }

        Entity vehicle = nearbyVehicle(driver, position);
        if (vehicle == null) {
            return;
        }

        PositionComponent car = vehicle.getComponent(PositionComponent.class).orElseThrow();
        List<GridPoint> route = drivingRoute(tileAt(car.x(), car.y()), movement);
        if (route.isEmpty()) {
            nextAttempt.put(driver.getId(), time + 120);
            return;
        }

        Trip trip = new Trip(vehicle, movement, route);
        if (canBoard(position, car)) {
            board(driver, trip, time);
            return;
        }

        reserved.add(vehicle);
        pickups.put(driver, new Pickup(trip, time + PICKUP_TIMEOUT));
        moveToPickup(driver, movement, car);
    }

    private Entity nearbyVehicle(Entity driver, PositionComponent position) {
        GridPoint start = tileAt(position.x(), position.y());
        int radius = (int) Math.ceil(PICKUP_RADIUS / map.getTileSize());
        Entity best = null;
        double bestDistance = PICKUP_RADIUS;
        boolean aware = driver.hasComponent(OutbreakAwarenessComponent.class);
        Entity owned = ownedCars.get(driver.getId());
        for (int y = start.y() - radius; y <= start.y() + radius; y++) {
            for (int x = start.x() - radius; x <= start.x() + radius; x++) {
                List<Entity> options = parked.get(new GridPoint(x, y));
                if (options == null) {
                    continue;
                }

                for (Entity option : options) {
                    if ((!aware && option != owned) || reserved.contains(option)) {
                        continue;
                    }
                    PositionComponent car = option.getComponent(PositionComponent.class).orElseThrow();
                    double distance = Math.hypot(car.x() - position.x(), car.y() - position.y());
                    if (distance >= bestDistance || !road(tileAt(car.x(), car.y()))
                            || FactionPolicy.keepsQuietAt(world, driver, car.x(), car.y())
                            || !map.isInside(start.x(), start.y())
                            || !map.areConnected(start.x(), start.y(), x, y)) {
                        continue;
                    }
                    RoadVehicle vehicle = option.getComponent(RoadVehicle.class).orElseThrow();
                    if ((vehicle.getRemainingRange() > EPSILON || fuelNear(driver, car) != null)
                            && (!vehicle.needsRepair() || repairSuppliesNear(driver, car) != null)) {
                        best = option;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    private void updatePickups(long time) {
        for (var iterator = pickups.entrySet().iterator(); iterator.hasNext();) {
            var entry = iterator.next();
            Entity driver = entry.getKey();
            Pickup pickup = entry.getValue();
            Trip trip = pickup.trip();
            PositionComponent car = trip.vehicle.getComponent(PositionComponent.class).orElseThrow();
            PositionComponent position = driver.getComponent(PositionComponent.class).orElseThrow();
            MovementComponent movement = driver.getComponent(MovementComponent.class).orElseThrow();
            boolean approaching = movement.getDestinationX() == car.x() && movement.getDestinationY() == car.y();
            boolean sameTrip = approaching || trip.matches(movement);
            if (eligible(driver) && sameTrip && time < pickup.expiresAt()
                    && !FactionPolicy.keepsQuietAt(world, driver, car.x(), car.y())) {
                if (canBoard(position, car)) {
                    restoreDestination(driver, movement, trip);
                    board(driver, trip, time);
                } else if (approaching && movement.hasDestination()) {
                    continue;
                } else if (!approaching) {
                    moveToPickup(driver, movement, car);
                    continue;
                } else {
                    restoreDestination(driver, movement, trip);
                }
            } else if (approaching && eligible(driver)) {
                restoreDestination(driver, movement, trip);
            }

            reserved.remove(trip.vehicle);
            nextAttempt.put(driver.getId(), time + 120);
            iterator.remove();
        }
    }

    private boolean canBoard(PositionComponent position, PositionComponent car) {
        return tileAt(position.x(), position.y()).equals(tileAt(car.x(), car.y()))
                && Math.hypot(car.x() - position.x(), car.y() - position.y()) <= BOARDING_RADIUS;
    }

    private void restoreDestination(Entity driver, MovementComponent movement, Trip trip) {
        driver.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
        movement.setDestination(trip.destinationX, trip.destinationY);
    }

    private void moveToPickup(Entity driver, MovementComponent movement, PositionComponent car) {
        driver.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
        movement.setDestination(car.x(), car.y());
    }

    private void board(Entity driver, Trip trip, long time) {
        Entity vehicle = trip.vehicle;
        PositionComponent position = vehicle.getComponent(PositionComponent.class).orElseThrow();
        GridPoint tile = tileAt(position.x(), position.y());
        List<Entity> options = parked.get(tile);
        if (options == null || !options.contains(vehicle) || !road(tile) || laneOccupants.containsKey(tile)) {
            return;
        }
        RoadVehicle car = vehicle.getComponent(RoadVehicle.class).orElseThrow();
        boolean empty = car.getRemainingRange() <= EPSILON;
        boolean damaged = car.needsRepair();
        InventoryComponent fuel = empty ? fuelNear(driver, position) : null;
        InventoryComponent repairSupplies = damaged ? repairSuppliesNear(driver, position) : null;
        if (empty && fuel == null || damaged && repairSupplies == null) {
            return;
        }
        if (damaged) {
            repairSupplies.remove(ResourceType.SPARE_PARTS, 1);
            car.repair(REPAIR_CONDITION);
            chronicle.publish(world, time, EventCategory.SURVIVAL, EventImportance.IMPORTANT,
                    "Agent #" + driver.getId() + " restored a broken-down vehicle to service.", driver.getId());
        }
        if (empty) {
            fuel.remove(ResourceType.GASOLINE, 1);
            car.addFuel(RANGE_PER_FUEL_UNIT);
            chronicle.publish(world, time, EventCategory.SURVIVAL, EventImportance.NORMAL,
                    "Agent #" + driver.getId() + " refuelled a roadside vehicle.", driver.getId());
        }
        options.remove(vehicle);
        if (options.isEmpty()) {
            parked.remove(tile);
        }
        car.board(driver.getId());
        laneOccupants.put(tile, vehicle);
        driver.addComponent(new DrivingComponent(vehicle.getId()));
        driver.addComponent(position);
        driver.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
        trips.put(driver, trip);
        boardRelatives(driver, trip, position, time);
        String action = ownedCars.get(driver.getId()) == vehicle
                ? " drove their own vehicle." : " took a roadside vehicle.";
        chronicle.publish(world, time, EventCategory.SURVIVAL, EventImportance.NORMAL,
                "Agent #" + driver.getId() + action, driver.getId());
    }

    private void boardRelatives(Entity driver, Trip trip, PositionComponent car, long time) {
        RelationshipComponent relationships = driver.getComponent(RelationshipComponent.class).orElse(null);
        if (relationships == null) {
            return;
        }

        for (Relationship relationship : relationships.getRelationships()) {
            boolean family = switch (relationship.getType()) {
                case PARENT, CHILD, PARTNER, SIBLING, GRANDPARENT, GRANDCHILD -> true;
                default -> false;
            };
            Entity relative = family ? world.getEntity(relationship.getTargetId()).orElse(null) : null;
            if (relative == null || relative == driver || relative.hasComponent(DrivingComponent.class)
                    || relative.hasComponent(RoadPassenger.class) || relative.hasComponent(FerryPassenger.class)
                    || pickups.containsKey(relative) || !followsTrip(relative, trip)) {
                continue;
            }

            PositionComponent from = relative.getComponent(PositionComponent.class).orElse(null);
            if (from != null && canBoard(from, car)) {
                relative.addComponent(new RoadPassenger(trip.vehicle.getId()));
                relative.addComponent(car);
                relative.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
                trip.passengers.add(relative);
                chronicle.publish(world, time, EventCategory.SOCIAL, EventImportance.NORMAL,
                        "Agent #" + relative.getId() + " joined a family member's vehicle trip.",
                        driver.getId(), relative.getId());
                if (trip.passengers.size() == PASSENGER_SEATS) {
                    break;
                }
            }
        }
    }

    private boolean followsTrip(Entity passenger, Trip trip) {
        return !passenger.hasComponent(ZombieComponent.class)
                && passenger.getComponent(HealthComponent.class).map(HealthComponent::isAlive).orElse(false)
                && passenger.getComponent(MovementComponent.class).map(trip::matches).orElse(false)
                && !passenger.getComponent(ThreatComponent.class).map(ThreatComponent::isActivelyFleeing).orElse(false)
                && !passenger.getComponent(CombatComponent.class).map(CombatComponent::isFighting).orElse(false)
                && !passenger.getComponent(ActivityComponent.class)
                        .map(activity -> activity.getIntendedActivity() == ActivityType.ISOLATING).orElse(false);
    }

    private InventoryComponent fuelNear(Entity driver, PositionComponent car) {
        return suppliesNear(driver, car, fuelStops, stock -> stock.has(ResourceType.GASOLINE, 1));
    }

    private InventoryComponent repairSuppliesNear(Entity driver, PositionComponent car) {
        double mechanics = driver.getComponent(SkillComponent.class).map(skills ->
                skills.getLevel(SkillType.MECHANICS)).orElse(0.0);
        return mechanics < REPAIR_SKILL ? null : suppliesNear(driver, car, workshops,
                stock -> stock.has(ResourceType.TOOLS, 1) && stock.has(ResourceType.SPARE_PARTS, 1));
    }

    private InventoryComponent suppliesNear(Entity driver, PositionComponent car, List<Entity> stops,
                                            Predicate<InventoryComponent> available) {
        InventoryComponent personal = driver.getComponent(InventoryComponent.class).orElse(null);
        if (personal != null && available.test(personal)) {
            return personal;
        }

        for (Entity stop : stops) {
            PositionComponent origin = stop.getComponent(PositionComponent.class).orElse(null);
            if (origin == null || Math.hypot(car.x() - origin.x(), car.y() - origin.y()) > ROADSIDE_SERVICE_RADIUS
                    || !stop.getComponent(StructuralIntegrityComponent.class)
                            .map(structure -> structure.getIntegrity() >= 40).orElse(false)) {
                continue;
            }

            InventoryComponent supply = stop.getComponent(InventoryComponent.class).orElse(null);
            if (supply != null && available.test(supply)) {
                return supply;
            }
        }
        return null;
    }

    private List<GridPoint> drivingRoute(GridPoint start, MovementComponent movement) {
        List<RoadExit> exits = new ArrayList<>();
        GridPoint goal = tileAt(movement.getDestinationX(), movement.getDestinationY());
        int radius = (int) Math.ceil(LAST_MILE / map.getTileSize());

        for (int y = Math.max(0, goal.y() - radius); y <= Math.min(map.getHeight() - 1, goal.y() + radius); y++) {
            for (int x = Math.max(0, goal.x() - radius); x <= Math.min(map.getWidth() - 1, goal.x() + radius); x++) {
                if (map.getTerrain(x, y) != TerrainType.ROAD
                        || !map.isInside(goal.x(), goal.y()) || !map.areConnected(x, y, goal.x(), goal.y())) {
                    continue;
                }
                double distance = Math.hypot(center(x) - movement.getDestinationX(),
                        center(y) - movement.getDestinationY());
                if (distance <= LAST_MILE) {
                    exits.add(new RoadExit(new GridPoint(x, y), distance));
                }
            }
        }

        exits.sort(Comparator.comparingDouble(RoadExit::distance));
        for (int index = 0; index < Math.min(4, exits.size()); index++) {
            List<GridPoint> route = pathfinder.findPath(map, start, exits.get(index).tile(),
                    NavigationProfile.STANDARD, this::road);
            if (route.size() > 1 && (route.size() - 1) * map.getTileSize() >= MIN_TRIP_METERS / 2) {
                return route;
            }
        }
        return List.of();
    }

    private boolean advance(Entity driver, Trip trip, ZombieBehaviorSystem zombies, long time) {
        RoadVehicle vehicle = trip.vehicle.getComponent(RoadVehicle.class).orElseThrow();
        PositionComponent origin = trip.vehicle.getComponent(PositionComponent.class).orElseThrow();
        double x = origin.x();
        double y = origin.y();
        GridPoint originalTile = tileAt(x, y);
        if (!road(originalTile) || FactionPolicy.keepsQuietAt(world, driver, x, y)) {
            return false;
        }
        double budget = SPEED;
        boolean queued = false;
        boolean reachedQuietPerimeter = false;
        while (budget > EPSILON && trip.waypoint < trip.route.size()) {
            GridPoint target = trip.route.get(trip.waypoint);
            if (!road(target)) {
                break;
            }
            if (FactionPolicy.keepsQuietAt(world, driver, center(target.x()), center(target.y()))) {
                reachedQuietPerimeter = true;
                break;
            }
            Entity ahead = laneOccupants.get(target);
            if (ahead != null && ahead != trip.vehicle) {
                queued = true;
                break;
            }
            double dx = center(target.x()) - x;
            double dy = center(target.y()) - y;
            double distance = Math.hypot(dx, dy);
            if (distance <= EPSILON) {
                trip.waypoint++;
                continue;
            }
            double step = vehicle.travel(Math.min(budget, distance));
            if (step <= EPSILON) {
                break;
            }
            x += dx / distance * step;
            y += dy / distance * step;
            budget -= step;
            if (step >= distance - EPSILON) {
                trip.waypoint++;
            }
        }

        if (budget < SPEED) {
            trip.waitingInTraffic = 0;
            laneOccupants.remove(originalTile, trip.vehicle);
            laneOccupants.put(tileAt(x, y), trip.vehicle);
            PositionComponent position = new PositionComponent(x, y);
            trip.vehicle.addComponent(position);
            driver.addComponent(position);
            for (Entity passenger : trip.passengers) {
                passenger.addComponent(position);
            }
            if (time % 5 == 0) {
                zombies.emitSound(new SoundEvent(trip.vehicle.getId(), SoundType.CAR_ENGINE, x, y, time, time + 5));
            }
        }
        if (queued && budget == SPEED && ++trip.waitingInTraffic >= TRAFFIC_PATIENCE_SECONDS) {
            return false;
        }

        if (vehicle.needsRepair()) {
            chronicle.publish(world, time, EventCategory.SURVIVAL, EventImportance.IMPORTANT,
                    "Agent #" + driver.getId() + " continued on foot after a vehicle broke down.", driver.getId());
            return false;
        }
        return !reachedQuietPerimeter && trip.waypoint < trip.route.size() && road(trip.route.get(trip.waypoint))
                && vehicle.getRemainingRange() > EPSILON;
    }

    private void endTrip(Entity driver, Trip trip) {
        Entity vehicle = trip.vehicle;
        for (Entity passenger : trip.passengers) {
            passenger.removeComponent(RoadPassenger.class);
            passenger.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
        }
        driver.removeComponent(DrivingComponent.class);
        driver.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
        PositionComponent position = vehicle.getComponent(PositionComponent.class).orElseThrow();
        laneOccupants.remove(tileAt(position.x(), position.y()), vehicle);
        park(vehicle);
    }

    private void park(Entity entity) {
        entity.getComponent(RoadVehicle.class).orElseThrow().park();
        PositionComponent position = entity.getComponent(PositionComponent.class).orElseThrow();
        parked.computeIfAbsent(tileAt(position.x(), position.y()), ignored -> new ArrayList<>()).add(entity);
    }

    private boolean eligible(Entity driver) {
        return !driver.hasComponent(FerryPassenger.class)
                && (driver.hasComponent(OutbreakAwarenessComponent.class) || ownedCars.containsKey(driver.getId()))
                && driver.getComponent(HealthComponent.class).map(HealthComponent::isAlive).orElse(false)
                && driver.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(0) >= 18
                && driver.getComponent(ThreatComponent.class).map(threat -> !threat.isActivelyFleeing()).orElse(true)
                && driver.getComponent(CombatComponent.class).map(combat -> !combat.isFighting()).orElse(true);
    }

    private boolean road(GridPoint tile) {
        return map.isInside(tile.x(), tile.y()) && map.getTerrain(tile.x(), tile.y()) == TerrainType.ROAD;
    }

    private GridPoint tileAt(double x, double y) {
        return new GridPoint((int) Math.floor(x / map.getTileSize()), (int) Math.floor(y / map.getTileSize()));
    }

    private double center(int tile) {
        return (tile + 0.5) * map.getTileSize();
    }
}
