package com.zsim.core.simulation;

import com.zsim.core.defense.BuildingDefenseSystem;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.population.EquipmentGenerator;
import com.zsim.core.simulation.systems.*;
import com.zsim.core.time.SimulationClock;
import com.zsim.core.world.WorldState;
import com.zsim.core.zombie.ZombieConfig;

import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;

public final class SimulationEngine {

    private final com.zsim.core.simulation.systems
            .CooperationSystem cooperationSystem =
            new com.zsim.core.simulation.systems
                    .CooperationSystem();


    private final com.zsim.core.simulation.systems
            .PsychologySystem psychologySystem =
            new com.zsim.core.simulation.systems
                    .PsychologySystem();

    private final com.zsim.core.simulation.systems
            .ExperienceSystem experienceSystem =
            new com.zsim.core.simulation.systems
                    .ExperienceSystem();

    private final com.zsim.core.simulation.systems
            .PanicMovementSystem panicMovementSystem =
            new com.zsim.core.simulation.systems
                    .PanicMovementSystem();


    private final com.zsim.core.simulation.systems
            .HistorySystem historySystem =
            new com.zsim.core.simulation.systems
                    .HistorySystem();

    private final com.zsim.core.events
            .PopulationChronicle populationChronicle =
            new com.zsim.core.events
                    .PopulationChronicle();

    public com.zsim.core.events.EventChronicle getChronicle() {

        return historySystem.getChronicle();
    }

    public com.zsim.core.events.PopulationChronicle
            getPopulationChronicle() {

        return populationChronicle;
    }


    private final com.zsim.core.simulation.systems
            .CommunicationSystem communicationSystem =
            new com.zsim.core.simulation.systems
                    .CommunicationSystem(historySystem.getChronicle());


    private static final long TICK_SECONDS = 1;
    private static final double BASE_SIMULATION_SPEED = 60.0;
    private static final int MAX_TICKS_PER_UPDATE = 1000;
    private static final double MAX_DESKTOP_BACKLOG = 180.0;
    private static final double MAX_DESKTOP_WORK_BURST_NANOS = 25_000_000;
    private static final double DESKTOP_SPEED_SAMPLE_SECONDS = 0.75;

    private final WorldState world;
    private final SimulationClock clock;

    private List<Entity> humans;
    private final EvacuationSystem evacuation = new EvacuationSystem();

    private final RoadTransportSystem roadTransport;
    private final LakeTransportSystem lakeTransport;

    private final MovementSystem movementSystem =
            new MovementSystem();

    private final BuildingDefenseSystem buildingDefenseSystem =
            new BuildingDefenseSystem();

    private final FactionSystem factionSystem = new FactionSystem();

    private final DailyRoutineSystem dailyRoutineSystem =
            new DailyRoutineSystem();

    private final SurvivalNeedsSystem survivalNeedsSystem =
            new SurvivalNeedsSystem();

    private final IndoorMovementSystem indoorMovementSystem =
            new IndoorMovementSystem();

    private final InfectionSystem infectionSystem =
            new InfectionSystem();

    private final ReanimationSystem reanimationSystem =
            new ReanimationSystem();

    private final ZombieBehaviorSystem zombieBehaviorSystem =
            new ZombieBehaviorSystem();

    private final FleeBehaviorSystem fleeBehaviorSystem =
            new FleeBehaviorSystem();

    private final OutbreakAwarenessSystem awarenessSystem =
            new OutbreakAwarenessSystem();

    private final SurvivorBehaviorSystem survivorBehaviorSystem =
            new SurvivorBehaviorSystem(historySystem.getChronicle());

    private final CombatSystem combatSystem =
            new CombatSystem();

    private final CivilianPerceptionSystem civilianPerception =
            new CivilianPerceptionSystem();

    private final InfrastructureSystem infrastructure = new InfrastructureSystem();

    public InfrastructureSystem getInfrastructure() {
        return infrastructure;
    }

    private final WaterSupplySystem waterSupplySystem = new WaterSupplySystem(historySystem.getChronicle());

    private final OutbreakSystem outbreakSystem;

    private boolean paused = true;
    private int speed = 1;

    private double accumulatedSeconds = 0;
    private final LongSupplier nanoTime;
    private double desktopPendingSeconds;
    private double desktopWorkCredit;
    private double desktopSampleSeconds;
    private long desktopSampleTicks;
    private double desktopPlaybackRate = Double.NaN;
    private long tickCount = 0;

    public SimulationEngine(
            WorldState world,
            int outbreakAge
    ) {
        this(world, outbreakAge, System::nanoTime);
    }

    SimulationEngine(WorldState world, int outbreakAge, LongSupplier nanoTime) {
        this.world = Objects.requireNonNull(world);
        this.nanoTime = Objects.requireNonNull(nanoTime);

        if (outbreakAge < 0) {

            throw new IllegalArgumentException(
                    "Outbreak age cannot be negative."
            );
        }

        clock = new SimulationClock();

        clock.advance(
                outbreakAge * SimulationClock.SECONDS_PER_DAY
        );

        humans = world.getEntities()
                .stream()
                .filter(entity ->
                        entity.hasComponent(HumanComponent.class))
                .toList();

        new EquipmentGenerator().generate(world);
        waterSupplySystem.initialize(world);
        roadTransport = new RoadTransportSystem(world, historySystem.getChronicle());
        lakeTransport = new LakeTransportSystem(world, historySystem.getChronicle());

        outbreakSystem = new OutbreakSystem(
                clock.getElapsedSeconds()
        );

        awarenessSystem.update(
                humans,
                clock.getElapsedSeconds()
        );

        updateHumanBehavior(clock.getElapsedSeconds());
    }

    public void update(double deltaTime) {
        validateDelta(deltaTime);
        if (paused) {
            return;
        }
        accumulatedSeconds += deltaTime * BASE_SIMULATION_SPEED * speed;
        for (int ticks = 0; accumulatedSeconds >= TICK_SECONDS && ticks < MAX_TICKS_PER_UPDATE; ticks++) {
            tick();
            accumulatedSeconds -= TICK_SECONDS;
        }
    }

    public void updateForDesktop(double deltaTime) {
        validateDelta(deltaTime);
        if (paused) {
            return;
        }

        desktopPendingSeconds = Math.min(MAX_DESKTOP_BACKLOG,
                desktopPendingSeconds + deltaTime * BASE_SIMULATION_SPEED * speed);

        double workShare = switch (speed) {
            case 1 -> 0.48;
            case 2 -> 0.57;
            case 5 -> 0.68;
            case 10 -> 0.80;
            default -> 0.95;
        };
        desktopWorkCredit = Math.min(workShare * MAX_DESKTOP_WORK_BURST_NANOS,
                desktopWorkCredit + deltaTime * workShare * 1_000_000_000);

        long before = tickCount;
        if (desktopWorkCredit > 0 && desktopPendingSeconds >= TICK_SECONDS) {
            long startedAt = nanoTime.getAsLong();
            long spent;
            do {
                tick();
                desktopPendingSeconds -= TICK_SECONDS;
                spent = nanoTime.getAsLong() - startedAt;
            } while (desktopPendingSeconds >= TICK_SECONDS && spent < desktopWorkCredit);

            // A long tick borrows from later frames. Higher speeds can spend more
            // of the available wall time advancing the simulation.
            desktopWorkCredit -= spent;
        }

        desktopSampleTicks += tickCount - before;
        desktopSampleSeconds += deltaTime;
        if (desktopSampleSeconds >= DESKTOP_SPEED_SAMPLE_SECONDS) {
            desktopPlaybackRate = desktopSampleTicks * TICK_SECONDS / (desktopSampleSeconds * BASE_SIMULATION_SPEED);
            desktopSampleSeconds = 0;
            desktopSampleTicks = 0;
        }
    }

    private static void validateDelta(double deltaTime) {
        if (!Double.isFinite(deltaTime) || deltaTime < 0) {
            throw new IllegalArgumentException("Invalid delta time.");
        }
    }

    private void resetDesktopPacing() {
        desktopPendingSeconds %= TICK_SECONDS;
        desktopWorkCredit = 0;
        desktopSampleSeconds = 0;
        desktopSampleTicks = 0;
        desktopPlaybackRate = Double.NaN;
    }

    private void tick() {

        clock.advance(TICK_SECONDS);

        long time = clock.getElapsedSeconds();

        boolean minuteUpdate =
                time % 60 == 0;

        boolean behaviorUpdate =
                tickCount == 0
                || time % ZombieConfig.BEHAVIOR_INTERVAL == 0;

        if (minuteUpdate) {

            outbreakSystem.update(
                    world, humans, infectionSystem, time
            );

            infectionSystem.update(world, humans, time);
            if (outbreakSystem.hasStarted()) {
                infrastructure.update(world, outbreakSystem.getOutbreakTime(), time,
                        historySystem.getChronicle(), zombieBehaviorSystem);
            }
        }

        if (behaviorUpdate) {

            reanimationSystem.update(
                    world, humans, time
            );

            initializeZombieHealth();

            zombieBehaviorSystem.update(
                    world,
                    humans,
                    infectionSystem,
                    time
            );

            civilianPerception.update(
                    world, humans, time
            );

            communicationSystem.update(world, humans, zombieBehaviorSystem, time, infrastructure);

            awarenessSystem.update(humans, time);

            // Unaware civilians do not automatically
            // recognize or attack zombie entities.
            List<Entity> recognizedParticipants =
                    humans.stream()
                            .filter(entity ->
                                    entity.hasComponent(
                                            ZombieComponent.class
                                    )
                                    || entity.hasComponent(
                                            OutbreakAwarenessComponent.class
                                    ))
                            .toList();

            combatSystem.update(
                    world,
                    recognizedParticipants,
                    zombieBehaviorSystem,
                    time
            );

            // Keep zombies in the list for threat
            // detection, but exclude active fighters
            // from automatic fleeing.
            List<Entity> fleeCandidates =
                    recognizedParticipants.stream()
                    .filter(entity ->
                            entity.hasComponent(
                                    ZombieComponent.class
                            ) || !isFighting(entity))
                    .toList();

            fleeBehaviorSystem.update(
                    world,
                    fleeCandidates,
                    time
            );

            awarenessSystem.update(humans, time);

        } else {

            zombieBehaviorSystem.update(
                    world,
                    humans,
                    infectionSystem,
                    time
            );

            civilianPerception.observeAttacks(
                    world, humans, time
            );

            awarenessSystem.update(humans, time);
        }

        if (tickCount == 0 || minuteUpdate) {

            updateHumanBehavior(time);
        }

        if (outbreakSystem.hasStarted() && time % 300 == 0) {
            factionSystem.update(world, humans, time, historySystem.getChronicle());
        }

        buildingDefenseSystem.updateConstruction(
                world, humans, time
        );

        panicMovementSystem.update(humans, time);

        roadTransport.update(humans, zombieBehaviorSystem, time);
        lakeTransport.beforeWalking(humans, time);

        movementSystem.update(
                world,
                humans,
                TICK_SECONDS,
                time
        );

        lakeTransport.afterWalking();

        indoorMovementSystem.update(
                world, humans, time, TICK_SECONDS
        );

        if (minuteUpdate) {

            waterSupplySystem.update(humans, outbreakSystem.hasStarted(), time);
            survivalNeedsSystem.update(world, humans, time);
        }

        if (evacuation.recordDepartures(world, humans, time, historySystem.getChronicle())) {
            humans = humans.stream().filter(human -> !human.hasComponent(EvacuatedComponent.class)).toList();
        }

        if (tickCount == 0 || time % 5 == 0) {
            psychologySystem.update(world, time);
            experienceSystem.update(
                    world, time,
                    historySystem.getChronicle()
            );
            if (tickCount == 0 || time % 30 == 0) {

                cooperationSystem.update(
                        world,
                        time,
                        historySystem.getChronicle()
                );
            }

            historySystem.update(world, time);
            populationChronicle.update(world, time);
        }

        tickCount++;
    }

    private void initializeZombieHealth() {

        for (Entity entity : humans) {

            boolean activeZombie = entity
                    .getComponent(ZombieComponent.class)
                    .map(ZombieComponent::isActive)
                    .orElse(false);

            if (activeZombie
                    && !entity.hasComponent(
                            ZombieHealthComponent.class
                    )) {

                entity.addComponent(
                        new ZombieHealthComponent(
                                entity.getComponent(
                                        ZombieVariantComponent.class
                                )
                                .map(component ->
                                        component.variant().getHealth())
                                .orElse(100.0)
                        )
                );
            }
        }
    }

    private boolean isFighting(Entity entity) {

        return entity
                .getComponent(CombatComponent.class)
                .map(CombatComponent::isFighting)
                .orElse(false);
    }

    private void updateHumanBehavior(long time) {

        List<Entity> civilians = humans.stream()
                .filter(entity ->
                        !entity.hasComponent(ZombieComponent.class) && !entity.hasComponent(FerryPassenger.class)
                                && !entity.hasComponent(RoadPassenger.class))
                .filter(entity ->
                        !entity.hasComponent(
                                OutbreakAwarenessComponent.class
                        ))
                .filter(entity -> !isFighting(entity))
                .filter(entity ->
                        !entity.getComponent(
                                CivilianSuspicionComponent.class
                        )
                        .map(CivilianSuspicionComponent::isObserving)
                        .orElse(false))
                .filter(entity ->
                        !entity.getComponent(ThreatComponent.class)
                                .map(ThreatComponent::isFleeing)
                                .orElse(false))
                .toList();

        dailyRoutineSystem.update(
                world, civilians, time
        );

        List<Entity> survivors = humans.stream()
                .filter(entity -> !entity.hasComponent(FerryPassenger.class) && !entity.hasComponent(RoadPassenger.class))
                .filter(entity -> !isFighting(entity))
                .toList();

        survivorBehaviorSystem.update(
                world, survivors, time
        );
    }

    public void togglePaused() {
        setPaused(!paused);
    }

    public void setPaused(boolean paused) {
        if (this.paused != paused) {
            resetDesktopPacing();
            this.paused = paused;
        }
    }

    public boolean isPaused() {
        return paused;
    }

    public void setSpeed(int speed) {

        if (speed != 1
                && speed != 2
                && speed != 5
                && speed != 10
                && speed != 50) {

            throw new IllegalArgumentException(
                    "Unsupported simulation speed."
            );
        }

        if (this.speed != speed) {
            resetDesktopPacing();
            this.speed = speed;
        }
    }

    public double getDesktopPlaybackRate() {
        return desktopPlaybackRate;
    }

    public int getSpeed() {
        return speed;
    }

    public SimulationClock getClock() {
        return clock;
    }

    public WorldState getWorld() {
        return world;
    }

    public long getTickCount() {
        return tickCount;
    }

    public List<Entity> getHumans() {
        return humans;
    }

    public int getHumanCount() {
        return humans.size() + world.getEvacuatedCount();
    }

    public boolean hasOutbreakStarted() {
        return outbreakSystem.hasStarted();
    }

    public int getAwareSurvivorCount() {

        int count = 0;

        for (Entity human : humans) {

            boolean alive = human
                    .getComponent(HealthComponent.class)
                    .map(HealthComponent::isAlive)
                    .orElse(false);

            if (alive && human.hasComponent(
                    OutbreakAwarenessComponent.class
            )) {

                count++;
            }
        }

        return count;
    }

    public int getDestroyedZombieCount() {

        int count = 0;

        for (Entity entity : humans) {

            boolean destroyed = entity
                    .getComponent(ZombieComponent.class)
                    .map(zombie -> !zombie.isActive())
                    .orElse(false);

            if (destroyed) {
                count++;
            }
        }

        return count;
    }

    public record PopulationStats(
            int living,
            int infected,
            int dead,
            int zombies,
            int evacuated
    ) {
        public PopulationStats(int living, int infected, int dead, int zombies) {
            this(living, infected, dead, zombies, 0);
        }

        public int healthy() {
            return living - infected;
        }

        public int total() {
            return living + dead + zombies + evacuated;
        }

        public double infectionPercentage() {

            return living == 0
                    ? 0
                    : infected * 100.0 / living;
        }
    }

    public PopulationStats getPopulationStats() {

        int living = 0;
        int infected = 0;
        int dead = 0;
        int zombies = 0;

        for (Entity entity : humans) {

            ZombieComponent zombie = entity
                    .getComponent(ZombieComponent.class)
                    .orElse(null);

            if (zombie != null) {

                if (zombie.isActive()) {
                    zombies++;
                } else {
                    dead++;
                }

                continue;
            }

            HealthComponent health = entity
                    .getComponent(HealthComponent.class)
                    .orElse(null);

            if (health == null || !health.isAlive()) {

                dead++;
                continue;
            }

            living++;

            if (health.isInfected()) {
                infected++;
            }
        }

        return new PopulationStats(
                living, infected, dead, zombies, world.getEvacuatedCount()
        );
    }
}
