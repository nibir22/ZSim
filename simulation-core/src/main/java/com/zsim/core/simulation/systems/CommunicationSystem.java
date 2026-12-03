package com.zsim.core.simulation.systems;

import com.zsim.core.communication.CommunicationConfig;
import com.zsim.core.communication.DangerReport;
import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.events.EventCategory;
import com.zsim.core.events.EventChronicle;
import com.zsim.core.events.EventImportance;
import com.zsim.core.resources.ResourceType;
import com.zsim.core.perception.BuildingVisibility;
import com.zsim.core.personality.PersonalityAttribute;
import com.zsim.core.schedule.ActivityType;
import com.zsim.core.sound.SoundEvent;
import com.zsim.core.sound.SoundType;
import com.zsim.core.social.FactionPolicy;
import com.zsim.core.social.TrustModel;
import com.zsim.core.spatial.SpatialIndex;
import com.zsim.core.world.WorldState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CommunicationSystem {

    private final BuildingVisibility visibility =
            new BuildingVisibility();

    private final SpatialIndex nearbyHumans =
            new SpatialIndex(40);

    private static final long RADIO_INTERVAL = 3600;
    private static final double PORTABLE_RADIO_RANGE = 400;
    private static final double STATION_RADIO_RANGE = 1_800;
    private static final double FAMILY_WITNESS_RANGE = 30;
    private static final double FAMILY_REPLY_TRUST = 4;
    private final EventChronicle chronicle;

    public CommunicationSystem() {
        this(new EventChronicle());
    }

    public CommunicationSystem(EventChronicle chronicle) {
        this.chronicle = chronicle;
    }

    private static final String WARNING_REASON =
            "Credible warning from another survivor";

    private record Delivery(
            Entity recipient,
            DangerReport report
    ) {
    }

    private record Radio(InventoryComponent inventory, boolean batteryPowered, double range) {
    }

    public void update(WorldState world, List<Entity> humans, ZombieBehaviorSystem zombies, long time) {
        update(world, humans, zombies, time, null);
    }

    public void update(WorldState world, List<Entity> humans, ZombieBehaviorSystem zombies, long time,
                       InfrastructureSystem infrastructure) {
        visibility.initialize(world);

        nearbyHumans.clear();

        List<Entity> speakers = new ArrayList<>();
        List<Delivery> deliveries = new ArrayList<>();

        for (Entity human : humans) {

            if (!isLivingHuman(human)) {
                continue;
            }

            nearbyHumans.insert(human);

            human.getComponent(CommunicationComponent.class)
                    .ifPresent(communication ->
                            communication.forgetExpired(time));

            if (!human.hasComponent(
                    OutbreakAwarenessComponent.class
            )) {

                continue;
            }

            initializeDirectReport(human, time);

            CommunicationComponent communication = human
                    .getComponent(CommunicationComponent.class)
                    .orElse(null);

            if (communication != null
                    && !communication.getReports().isEmpty()
                    && time >= communication
                            .getNextCommunicationTime()) {

                speakers.add(human);
            }
        }

        // Collect deliveries before applying them.
        // Information cannot cross the entire map
        // through a chain of agents in one update.

        for (Entity speaker : speakers) {

            communicate(
                    world, speaker,
                    zombies,
                    deliveries,
                    time
            );
        }

        if (time % RADIO_INTERVAL == 0) {
            Set<InventoryComponent> usedRadios = new HashSet<>();
            if (time / RADIO_INTERVAL % 2 == 0) {
                broadcastFamilyRequests(world, humans, time, infrastructure, usedRadios);
                broadcastRadioWarnings(world, humans, deliveries, time, infrastructure, usedRadios);
            } else {
                broadcastRadioWarnings(world, humans, deliveries, time, infrastructure, usedRadios);
                broadcastFamilyRequests(world, humans, time, infrastructure, usedRadios);
            }
        }

        for (Delivery delivery : deliveries) {

            receive(
                    delivery.recipient(),
                    delivery.report(),
                    time
            );
        }
    }

    private void broadcastRadioWarnings(WorldState world, List<Entity> humans,
                                        List<Delivery> deliveries, long time, InfrastructureSystem infrastructure,
                                        Set<InventoryComponent> usedRadios) {
        for (Entity speaker : humans) {
            if (!isLivingHuman(speaker) || !speaker.hasComponent(OutbreakAwarenessComponent.class)) {
                continue;
            }

            CommunicationComponent information = speaker.getComponent(CommunicationComponent.class).orElse(null);
            PositionComponent position = speaker.getComponent(PositionComponent.class).orElse(null);
            if (information == null || position == null) {
                continue;
            }

            DangerReport report = information.getReports().stream()
                    .filter(candidate -> candidate.relayCount() < CommunicationConfig.MAX_RELAY_COUNT)
                    .max(Comparator.comparingLong(DangerReport::observedTime)
                            .thenComparingDouble(DangerReport::credibility))
                    .orElse(null);
            Radio radio = radioAt(world, speaker, position, infrastructure);
            if (report == null || radio == null || usedRadios.contains(radio.inventory())) {
                continue;
            }

            int recipients = 0;
            for (Entity recipient : nearbyHumans.findWithin(position.x(), position.y(), radio.range())) {
                if (recipient == speaker || report.originalSourceId() == recipient.getId()
                        || distance(speaker, recipient) <= CommunicationConfig.WARNING_RADIUS) {
                    continue;
                }

                double confidence = credibility(speaker, recipient, report) * 0.9;
                if (confidence < CommunicationConfig.MIN_CREDIBILITY
                        || !canReceiveRadio(world, recipient, radio, infrastructure, distance(speaker, recipient))
                        || knowsRadioReport(recipient, report)) {
                    continue;
                }

                deliveries.add(new Delivery(recipient, report.relay(confidence)));
                information.recordWarningSent();
                if (++recipients >= CommunicationConfig.MAX_RECIPIENTS) {
                    break;
                }
            }

            if (recipients > 0) {
                transmit(radio, usedRadios);
                chronicle.publish(world, time, EventCategory.SOCIAL, EventImportance.NORMAL,
                        "Agent #" + speaker.getId() + " broadcast a radio warning.", speaker.getId());
            }
        }
    }

    private void broadcastFamilyRequests(WorldState world, List<Entity> humans, long time,
                                         InfrastructureSystem infrastructure, Set<InventoryComponent> usedRadios) {
        for (Entity caller : humans) {
            FamilySearchComponent search = caller.getComponent(FamilySearchComponent.class).orElse(null);
            if (search == null || !search.canRequestByRadio(time) || !isLivingHuman(caller)
                    || !caller.hasComponent(OutbreakAwarenessComponent.class)
                    || caller.getComponent(ThreatComponent.class).map(ThreatComponent::isActivelyFleeing).orElse(false)) {
                continue;
            }

            PositionComponent from = caller.getComponent(PositionComponent.class).orElse(null);
            Radio sending = from == null ? null : radioAt(world, caller, from, infrastructure);
            if (sending == null || usedRadios.contains(sending.inventory())) {
                continue;
            }

            long relativeId = search.getLead().relativeId();
            Entity relative = world.getEntity(relativeId).orElse(null);
            boolean heard = false;
            for (Entity operator : nearbyHumans.findWithin(from.x(), from.y(), sending.range())) {
                if (operator == caller) {
                    continue;
                }

                PositionComponent listener = operator.getComponent(PositionComponent.class).orElseThrow();
                Radio responding = radioAt(world, operator, listener, infrastructure);
                if (responding == null || responding.inventory() == sending.inventory()
                        || distance(caller, operator) > responding.range()) {
                    continue;
                }

                if (!heard) {
                    transmit(sending, usedRadios);
                    search.requestedByRadio(time);
                    heard = true;
                    chronicle.publish(world, time, EventCategory.SOCIAL, EventImportance.NORMAL,
                            "Agent #" + caller.getId() + " radioed for news of Agent #" + relativeId + ".",
                            caller.getId());
                }

                if (usedRadios.contains(responding.inventory())
                        || TrustModel.getTrust(caller, operator.getId()) < FAMILY_REPLY_TRUST
                        || TrustModel.getTrust(operator, caller.getId()) < FAMILY_REPLY_TRUST) {
                    continue;
                }

                PositionComponent sighting = witnessPosition(operator, listener, relative);
                if (sighting == null || !search.recordRadioLead(relativeId, sighting, time)) {
                    continue;
                }

                transmit(responding, usedRadios);
                chronicle.publish(world, time, EventCategory.SOCIAL, EventImportance.IMPORTANT,
                        "Agent #" + operator.getId() + " radioed a sighting of Agent #" + relativeId + ".",
                        caller.getId(), operator.getId());
                break;
            }
        }
    }

    private PositionComponent witnessPosition(Entity witness, PositionComponent from, Entity relative) {
        if (relative == null || !isLivingHuman(relative) || relative.hasComponent(ZombieComponent.class)) {
            return null;
        }
        PositionComponent position = relative.getComponent(PositionComponent.class).orElse(null);
        return position != null && Math.hypot(position.x() - from.x(), position.y() - from.y()) <= FAMILY_WITNESS_RANGE
                && visibility.canSee(witness, relative) ? position : null;
    }

    private void transmit(Radio radio, Set<InventoryComponent> usedRadios) {
        if (radio.batteryPowered()) {
            radio.inventory().remove(ResourceType.BATTERIES, 1);
        }
        usedRadios.add(radio.inventory());
    }

    private boolean canReceiveRadio(WorldState world, Entity recipient, Radio senderRadio,
                                    InfrastructureSystem infrastructure, double distance) {
        PositionComponent position = recipient.getComponent(PositionComponent.class).orElseThrow();
        Radio radio = radioAt(world, recipient, position, infrastructure);
        return radio != null && radio.inventory() != senderRadio.inventory() && distance <= radio.range();
    }

    private boolean knowsRadioReport(Entity recipient, DangerReport report) {
        return recipient.getComponent(CommunicationComponent.class)
                .map(knowledge -> knowledge.getReports().stream().anyMatch(existing ->
                        existing.originalSourceId() == report.originalSourceId()
                                && existing.observedTime() >= report.observedTime()))
                .orElse(false);
    }

    private Radio radioAt(WorldState world, Entity operator, PositionComponent position,
                          InfrastructureSystem infrastructure) {
        Entity building = world.getEntity(visibility.buildingAt(position.x(), position.y())).orElse(null);
        InventoryComponent station = building == null ? null : building.getComponent(InventoryComponent.class).orElse(null);
        if (hasRadio(station) && infrastructure != null && infrastructure.isBuildingPowered(building)) {
            return new Radio(station, false, STATION_RADIO_RANGE);
        }

        InventoryComponent carried = operator.getComponent(InventoryComponent.class).orElse(null);
        if (hasRadio(carried) && carried.has(ResourceType.BATTERIES, 1)) {
            return new Radio(carried, true, PORTABLE_RADIO_RANGE);
        }
        return hasRadio(station) && station.has(ResourceType.BATTERIES, 1) ? new Radio(station, true, STATION_RADIO_RANGE) : null;
    }

    private boolean hasRadio(InventoryComponent inventory) {
        return inventory != null && inventory.has(ResourceType.COMMUNICATION_EQUIPMENT, 1);
    }

    private void initializeDirectReport(
            Entity human,
            long time
    ) {

        OutbreakAwarenessComponent awareness = human
                .getComponent(OutbreakAwarenessComponent.class)
                .orElseThrow();

        // A person who learned about the outbreak
        // through a warning is not an eyewitness.

        if (WARNING_REASON.equals(awareness.reason())) {

            return;
        }

        if (time - awareness.awarenessTime()
                >= CommunicationComponent.REPORT_LIFETIME) {

            return;
        }

        CommunicationComponent communication =
                communication(human);

        boolean alreadyReported = communication
                .getReports()
                .stream()
                .anyMatch(report ->
                        report.originalSourceId()
                                == human.getId());

        if (alreadyReported) {
            return;
        }

        Double dangerX = null;
        Double dangerY = null;

        long observedTime = awareness.awarenessTime();

        ThreatComponent threat = human
                .getComponent(ThreatComponent.class)
                .orElse(null);

        if (threat != null) {

            var latest = threat.getMemories()
                    .stream()
                    .max(Comparator.comparingLong(
                            memory -> memory.observedTime()
                    ))
                    .orElse(null);

            if (latest != null) {

                dangerX = latest.x();
                dangerY = latest.y();

                observedTime = latest.observedTime();
            }
        }

        communication.receive(
                new DangerReport(
                        human.getId(),
                        observedTime,
                        dangerX,
                        dangerY,
                        CommunicationConfig.DIRECT_CREDIBILITY,
                        0
                )
        );
    }

    private void communicate(
            WorldState world, Entity speaker,
            ZombieBehaviorSystem zombies,
            List<Delivery> deliveries,
            long time
    ) {

        PositionComponent position = speaker
                .getComponent(PositionComponent.class)
                .orElse(null);

        if (position == null) {
            return;
        }

        CommunicationComponent communication =
                communication(speaker);

        boolean fleeing = speaker
                .getComponent(ThreatComponent.class)
                .map(ThreatComponent::isActivelyFleeing)
                .orElse(false);

        boolean fighting = speaker
                .getComponent(CombatComponent.class)
                .map(CombatComponent::isFighting)
                .orElse(false);

        if (fighting) {
            return;
        }

        double sociability = personality(
                speaker,
                PersonalityAttribute.SOCIABILITY
        );

        double empathy = personality(
                speaker,
                PersonalityAttribute.EMPATHY
        );

        boolean willingToWarnStrangers =
                sociability + empathy >= 0.75;

        boolean shouting = fleeing && !FactionPolicy.keepsQuietAt(world, speaker, position.x(), position.y());
        double radius = shouting
                ? CommunicationConfig.WARNING_RADIUS
                : CommunicationConfig.TALK_RADIUS;

        List<Entity> recipients = nearbyHumans
                .findWithin(
                        position.x(),
                        position.y(),
                        radius
                )
                .stream()
                .filter(recipient ->
                        recipient.getId() != speaker.getId())
                .filter(this::isLivingHuman)
                .filter(recipient ->
                        visibility.canSee(speaker, recipient))
                .filter(recipient ->
                        willingToWarnStrangers
                        || sameHousehold(speaker, recipient))
                .sorted(
                        Comparator
                                .comparingDouble(
                                        (Entity recipient) ->
                                                distance(
                                                        speaker,
                                                        recipient
                                                )
                                )
                                .thenComparingLong(
                                        Entity::getId
                                )
                )
                .limit(CommunicationConfig.MAX_RECIPIENTS)
                .toList();

        boolean warnedAnyone = false;

        for (Entity recipient : recipients) {

            for (DangerReport report :
                    communication.getReports()) {

                if (report.originalSourceId()
                        == recipient.getId()) {

                    continue;
                }

                if (report.relayCount()
                        >= CommunicationConfig.MAX_RELAY_COUNT) {

                    continue;
                }

                double credibility = credibility(
                        speaker,
                        recipient,
                        report
                );

                if (credibility
                        < CommunicationConfig.MIN_CREDIBILITY) {

                    continue;
                }

                CommunicationComponent known = recipient
                        .getComponent(CommunicationComponent.class)
                        .orElse(null);

                if (known != null
                        && known.getReports().stream()
                        .anyMatch(existing ->
                                existing.originalSourceId()
                                        == report.originalSourceId()
                                && existing.observedTime()
                                        >= report.observedTime()
                                && existing.credibility()
                                        >= credibility)) {

                    continue;
                }

                deliveries.add(
                        new Delivery(
                                recipient,
                                report.relay(credibility)
                        )
                );

                communication.recordWarningSent();

                warnedAnyone = true;
            }
        }

        if (warnedAnyone) {

            communication.setNextCommunicationTime(
                    time + CommunicationConfig
                            .COMMUNICATION_COOLDOWN
            );

            if (shouting) {

                zombies.emitSound(
                        new SoundEvent(
                                speaker.getId(),
                                SoundType.SHOUTING,
                                position.x(),
                                position.y(),
                                time,
                                time + 10
                        )
                );
            }
        }
    }

    private double credibility(
            Entity speaker,
            Entity recipient,
            DangerReport report
    ) {

        double trust = personality(
                recipient,
                PersonalityAttribute.TRUST
        );

        var knownSpeaker = recipient.getComponent(TrustComponent.class)
                .map(trustRecords -> trustRecords.getRecord(speaker.getId())).orElse(null);
        double individualTrust = knownSpeaker == null ? 1 : 0.65 + 0.07 * knownSpeaker.getTrust();

        double trustMultiplier = (0.55 + trust * 0.45) * individualTrust;

        double relationshipMultiplier =
                sameHousehold(speaker, recipient)
                        ? 1.25 : 1.0;

        double relayMultiplier =
                report.relayCount() == 0
                        ? 1.0
                        : CommunicationConfig.RELAY_MULTIPLIER;

        return Math.min(
                0.98,
                report.credibility()
                        * trustMultiplier
                        * relationshipMultiplier
                        * relayMultiplier
        );
    }

    private void receive(
            Entity recipient,
            DangerReport report,
            long time
    ) {

        if (!isLivingHuman(recipient)) {
            return;
        }

        CommunicationComponent communication =
                communication(recipient);

        communication.forgetExpired(time);

        if (!communication.receive(report)) {
            return;
        }

        double suspicion = recipient
                .getComponent(CivilianSuspicionComponent.class)
                .map(CivilianSuspicionComponent::getSuspicion)
                .orElse(0.0);

        double cautiousness = personality(
                recipient,
                PersonalityAttribute.CAUTIOUSNESS
        );

        double threshold =
                CommunicationConfig.BELIEF_THRESHOLD
                - suspicion / 100.0 * 0.15
                - (cautiousness - 0.5) * 0.15;

        boolean alreadyAware = recipient.hasComponent(
                OutbreakAwarenessComponent.class
        );

        if (!alreadyAware
                && communication.getConfidence()
                        < threshold) {

            return;
        }

        if (!alreadyAware) {

            recipient.addComponent(
                    new OutbreakAwarenessComponent(
                            time,
                            WARNING_REASON
                    )
            );

            recipient
                    .getComponent(CivilianSuspicionComponent.class)
                    .ifPresent(
                            CivilianSuspicionComponent::clear
                    );

            recipient.getComponent(LeisureComponent.class)
                    .ifPresent(LeisureComponent::reset);

            recipient.getComponent(IndoorMovementComponent.class)
                    .ifPresent(IndoorMovementComponent::reset);

            recipient.getComponent(MovementComponent.class)
                    .ifPresent(
                            MovementComponent::clearDestination
                    );

            recipient.getComponent(NavigationComponent.class)
                    .ifPresent(NavigationComponent::clear);

            recipient.getComponent(ActivityComponent.class)
                    .ifPresent(activity -> {

                        activity.setCurrentActivity(
                                ActivityType.IDLE
                        );

                        activity.setIntendedActivity(
                                ActivityType.IDLE
                        );
                    });

            System.out.println(
                    "Agent #" + recipient.getId()
                    + " accepted outbreak warning"
                    + " | Original source: #"
                    + report.originalSourceId()
                    + " | Confidence: "
                    + Math.round(
                            communication.getConfidence() * 100
                    )
                    + "%"
            );
        }

        // Only remember locations explicitly contained
        // in received reports. Never read a hidden
        // zombie's actual current coordinates.

        for (DangerReport known :
                communication.getReports()) {

            if (!known.hasLocation()
                    || known.credibility() < 0.45) {

                continue;
            }

            ThreatComponent threat = recipient
                    .getComponent(ThreatComponent.class)
                    .orElseGet(() -> {

                        var created = new ThreatComponent();

                        recipient.addComponent(created);

                        return created;
                    });

            threat.rememberDanger(
                    known.dangerX(),
                    known.dangerY(),
                    known.observedTime()
            );
        }
    }

    private CommunicationComponent communication(
            Entity human
    ) {

        return human
                .getComponent(CommunicationComponent.class)
                .orElseGet(() -> {

                    var created =
                            new CommunicationComponent();

                    human.addComponent(created);

                    return created;
                });
    }

    private boolean sameHousehold(
            Entity first,
            Entity second
    ) {

        HouseholdComponent a = first
                .getComponent(HouseholdComponent.class)
                .orElse(null);

        HouseholdComponent b = second
                .getComponent(HouseholdComponent.class)
                .orElse(null);

        return a != null
                && b != null
                && a.householdId() == b.householdId();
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

    private double distance(
            Entity first,
            Entity second
    ) {

        PositionComponent a = first
                .getComponent(PositionComponent.class)
                .orElseThrow();

        PositionComponent b = second
                .getComponent(PositionComponent.class)
                .orElseThrow();

        return Math.hypot(
                a.x() - b.x(),
                a.y() - b.y()
        );
    }

    private boolean isLivingHuman(Entity entity) {

        return entity.hasComponent(HumanComponent.class)
                && !entity.hasComponent(ZombieComponent.class)
                && entity.getComponent(HealthComponent.class)
                        .map(HealthComponent::isAlive)
                        .orElse(false);
    }
}
