package com.zsim.core.residence;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.world.WorldState;

import java.util.Objects;

public final class ResidenceSystem {

    public enum Result {

        SUCCESS,
        INVALID_AGENT,
        INVALID_BUILDING,
        BUILDING_UNSAFE,
        NO_AVAILABLE_SPACE
    }

    private final WorldState world;

    public ResidenceSystem(WorldState world) {
        this.world = Objects.requireNonNull(world);
    }

    public void initializeResidents() {

        for (Entity entity : world.getEntities()) {

            ResidenceComponent residence = entity
                    .getComponent(ResidenceComponent.class)
                    .orElse(null);

            if (residence == null) {
                continue;
            }

            residence.getCurrentBuildingId()
                    .ifPresent(buildingId -> {

                        BuildingOccupancyComponent occupancy =
                                getOccupancy(buildingId);

                        if (occupancy == null
                                || !occupancy.addResident(
                                        entity.getId()
                                )) {

                            throw new IllegalStateException(
                                    "Cannot register resident "
                                    + entity.getId()
                                    + " in building "
                                    + buildingId
                            );
                        }
                    });

            residence.getTemporaryShelterId()
                    .ifPresent(buildingId -> {

                        BuildingOccupancyComponent occupancy =
                                getOccupancy(buildingId);

                        if (occupancy == null
                                || !occupancy.addTemporaryOccupant(
                                        entity.getId()
                                )) {

                            throw new IllegalStateException(
                                    "Cannot register temporary shelter."
                            );
                        }
                    });
        }
    }

    public Result relocate(
            long agentId,
            long newBuildingId,
            long simulationTime,
            String reason
    ) {

        ResidenceComponent residence =
                getResidence(agentId);

        if (residence == null) {
            return Result.INVALID_AGENT;
        }

        Entity building = world
                .getEntity(newBuildingId)
                .orElse(null);

        BuildingOccupancyComponent newOccupancy =
                getOccupancy(newBuildingId);

        if (building == null || newOccupancy == null) {
            return Result.INVALID_BUILDING;
        }

        if (!isHabitable(building)) {
            return Result.BUILDING_UNSAFE;
        }

        if (!newOccupancy.canAddResident(agentId)) {
            return Result.NO_AVAILABLE_SPACE;
        }

        // Register the new residence before releasing the old one.
        if (!newOccupancy.addResident(agentId)) {
            return Result.NO_AVAILABLE_SPACE;
        }

        residence.getCurrentBuildingId()
                .ifPresent(oldId -> {

                    if (oldId != newBuildingId) {

                        BuildingOccupancyComponent oldOccupancy =
                                getOccupancy(oldId);

                        if (oldOccupancy != null) {
                            oldOccupancy.removeResident(agentId);
                        }
                    }
                });

        releaseTemporaryShelter(agentId);

        residence.changeResidence(
                newBuildingId,
                simulationTime,
                reason
        );

        return Result.SUCCESS;
    }

    public Result assignTemporaryShelter(
            long agentId,
            long buildingId
    ) {

        ResidenceComponent residence =
                getResidence(agentId);

        if (residence == null) {
            return Result.INVALID_AGENT;
        }

        Entity building = world
                .getEntity(buildingId)
                .orElse(null);

        BuildingOccupancyComponent occupancy =
                getOccupancy(buildingId);

        if (building == null || occupancy == null) {
            return Result.INVALID_BUILDING;
        }

        if (!isHabitable(building)) {
            return Result.BUILDING_UNSAFE;
        }

        // Returning home is not a temporary shelter assignment.
        if (residence.getCurrentBuildingId()
                .orElse(Long.MIN_VALUE) == buildingId) {

            return releaseTemporaryShelter(agentId);
        }

        if (!occupancy.addTemporaryOccupant(agentId)) {
            return Result.NO_AVAILABLE_SPACE;
        }

        residence.getTemporaryShelterId()
                .ifPresent(previousId -> {

                    if (previousId != buildingId) {

                        BuildingOccupancyComponent previous =
                                getOccupancy(previousId);

                        if (previous != null) {
                            previous.removeTemporaryOccupant(
                                    agentId
                            );
                        }
                    }
                });

        residence.changeTemporaryShelter(buildingId);

        return Result.SUCCESS;
    }

    public Result releaseTemporaryShelter(long agentId) {

        ResidenceComponent residence =
                getResidence(agentId);

        if (residence == null) {
            return Result.INVALID_AGENT;
        }

        residence.getTemporaryShelterId()
                .ifPresent(buildingId -> {

                    BuildingOccupancyComponent occupancy =
                            getOccupancy(buildingId);

                    if (occupancy != null) {
                        occupancy.removeTemporaryOccupant(
                                agentId
                        );
                    }
                });

        residence.changeTemporaryShelter(null);

        return Result.SUCCESS;
    }

    public Result abandonResidence(
            long agentId,
            long simulationTime,
            String reason
    ) {

        ResidenceComponent residence =
                getResidence(agentId);

        if (residence == null) {
            return Result.INVALID_AGENT;
        }

        residence.getCurrentBuildingId()
                .ifPresent(buildingId -> {

                    BuildingOccupancyComponent occupancy =
                            getOccupancy(buildingId);

                    if (occupancy != null) {
                        occupancy.removeResident(agentId);
                    }
                });

        residence.changeResidence(
                null,
                simulationTime,
                reason
        );

        return Result.SUCCESS;
    }

    public boolean isHabitable(Entity building) {

        StructuralIntegrityComponent integrity = building
                .getComponent(
                        StructuralIntegrityComponent.class
                )
                .orElse(null);

        if (integrity == null) {
            return false;
        }

        return !integrity.isDestroyed()
                && integrity.getIntegrity() >= 40;
    }

    private ResidenceComponent getResidence(long agentId) {

        return world.getEntity(agentId)
                .flatMap(entity ->
                        entity.getComponent(
                                ResidenceComponent.class
                        ))
                .orElse(null);
    }

    private BuildingOccupancyComponent getOccupancy(
            long buildingId
    ) {

        return world.getEntity(buildingId)
                .flatMap(entity ->
                        entity.getComponent(
                                BuildingOccupancyComponent.class
                        ))
                .orElse(null);
    }
}
