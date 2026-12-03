package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;

import java.util.ArrayList;
import java.util.List;

public final class LakeTransportSystem {

    private static final double SPEED = 4;
    private static final int CAPACITY = 4;
    private static final double BOARDING_RADIUS = 1.5;

    private static final class Boat {
        private final Entity entity;
        private final LakeFerry route;
        private final List<Entity> passengers = new ArrayList<>();
        private final List<Entity> waitingHere = new ArrayList<>();
        private boolean calledFromOtherShore;
        private GridPoint dock;
        private long departedAt;
        private long arrivesAt;

        Boat(Entity entity) {
            this.entity = entity;
            route = entity.getComponent(LakeFerry.class).orElseThrow();
            dock = route.mainland();
        }
    }

    private record WalkingOrder(Entity human, MovementComponent movement, PositionComponent dock, double x, double y) {
    }

    private final WorldState world;
    private final TileMap map;
    private final EventChronicle chronicle;
    private final List<Boat> boats;
    private final List<WalkingOrder> walkingOrders = new ArrayList<>();

    public LakeTransportSystem(WorldState world, EventChronicle chronicle) {
        this.world = world;
        this.map = world.getTileMap();
        this.chronicle = chronicle;
        boats = world.getFerries().stream().map(Boat::new).toList();
    }

    public void beforeWalking(List<Entity> humans, long time) {
        if (boats.isEmpty()) {
            return;
        }

        for (Boat boat : boats) {
            advance(boat, time);
            boat.waitingHere.clear();
            boat.calledFromOtherShore = false;
        }

        for (Entity human : humans) {
            planTransfer(human, time);
        }

        for (Boat boat : boats) {
            if (boat.arrivesAt == 0 && (!boat.waitingHere.isEmpty() || boat.calledFromOtherShore)) {
                depart(boat, time);
            }
        }
    }

    public void afterWalking() {
        for (WalkingOrder order : walkingOrders) {
            PositionComponent position = order.human().getComponent(PositionComponent.class).orElseThrow();
            if (order.movement().hasDestination()
                    || Math.hypot(position.x() - order.dock().x(), position.y() - order.dock().y()) <= BOARDING_RADIUS) {
                order.movement().setDestination(order.x(), order.y());
            }
        }
        walkingOrders.clear();
    }

    private void planTransfer(Entity human, long time) {
        MovementComponent movement = human.getComponent(MovementComponent.class).orElse(null);
        if (movement == null || !movement.hasDestination()
                || human.hasComponent(FerryPassenger.class) || human.hasComponent(DrivingComponent.class)
                || human.hasComponent(RoadPassenger.class)
                || human.hasComponent(ZombieComponent.class)) {
            return;
        }
        PositionComponent position = human.getComponent(PositionComponent.class).orElse(null);
        if (position == null || !human.getComponent(HealthComponent.class).map(HealthComponent::isAlive).orElse(false)
                || human.getComponent(HumanComponent.class).map(HumanComponent::age).orElse(0) < 3
                || human.getComponent(CombatComponent.class).map(CombatComponent::isFighting).orElse(false)) {
            return;
        }

        GridPoint from = tile(position.x(), position.y());
        GridPoint to = tile(movement.getDestinationX(), movement.getDestinationY());
        if (!map.isInside(from.x(), from.y()) || !map.isInside(to.x(), to.y())
                || map.areConnected(from.x(), from.y(), to.x(), to.y())) {
            return;
        }

        for (Boat boat : boats) {
            GridPoint departure = boat.route.departure(map, from, to);
            if (departure == null) {
                continue;
            }

            PositionComponent dock = LakeFerry.center(map, departure);
            if (human.getComponent(ThreatComponent.class)
                    .map(threat -> threat.isDangerous(dock.x(), dock.y(), time)).orElse(false)) {
                return;
            }

            walkingOrders.add(new WalkingOrder(human, movement, dock, movement.getDestinationX(), movement.getDestinationY()));
            if (Math.hypot(position.x() - dock.x(), position.y() - dock.y()) > BOARDING_RADIUS) {
                movement.setDestination(dock.x(), dock.y());
            } else {
                movement.clearDestination();
                if (boat.arrivesAt == 0) {
                    if (boat.dock.equals(departure)) {
                        boat.waitingHere.add(human);
                    } else {
                        boat.calledFromOtherShore = true;
                    }
                }
            }
            return;
        }
    }

    private void depart(Boat boat, long time) {
        for (int i = 0; i < Math.min(CAPACITY, boat.waitingHere.size()); i++) {
            Entity human = boat.waitingHere.get(i);
            human.addComponent(new FerryPassenger(boat.entity.getId()));
            human.addComponent(LakeFerry.center(map, boat.dock));
            human.getComponent(NavigationComponent.class).ifPresent(NavigationComponent::clear);
            boat.passengers.add(human);
            chronicle.publish(world, time, EventCategory.SURVIVAL, EventImportance.NORMAL,
                    "Agent #" + human.getId() + " boarded the lake ferry.", human.getId());
        }
        var from = LakeFerry.center(map, boat.dock);
        var to = LakeFerry.center(map, boat.route.other(boat.dock));
        boat.departedAt = time;
        boat.arrivesAt = time + (long) Math.ceil(Math.hypot(to.x() - from.x(), to.y() - from.y()) / SPEED);
    }

    private void advance(Boat boat, long time) {
        if (boat.arrivesAt == 0) {
            return;
        }
        var from = LakeFerry.center(map, boat.dock);
        var to = LakeFerry.center(map, boat.route.other(boat.dock));
        double progress = Math.min(1, (double) (time - boat.departedAt) / (boat.arrivesAt - boat.departedAt));
        var location = new PositionComponent(from.x() + (to.x() - from.x()) * progress,
                from.y() + (to.y() - from.y()) * progress);
        boat.entity.addComponent(location);
        for (Entity passenger : boat.passengers) {
            passenger.addComponent(location);
        }

        if (time >= boat.arrivesAt) {
            boat.dock = boat.route.other(boat.dock);
            boat.arrivesAt = 0;
            for (Entity passenger : boat.passengers) {
                passenger.removeComponent(FerryPassenger.class);
            }
            boat.passengers.clear();
        }
    }

    private GridPoint tile(double x, double y) {
        return new GridPoint((int) Math.floor(x / map.getTileSize()), (int) Math.floor(y / map.getTileSize()));
    }
}
