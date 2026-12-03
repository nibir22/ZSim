package com.zsim.core.components;

import java.util.LinkedHashSet;
import java.util.Set;

public final class BuildingOccupancyComponent
        implements Component {

    private final int residentialCapacity;
    private final int shelterCapacity;

    private final Set<Long> residents =
            new LinkedHashSet<>();

    private final Set<Long> temporaryOccupants =
            new LinkedHashSet<>();

    public BuildingOccupancyComponent(
            int residentialCapacity,
            int shelterCapacity
    ) {

        if (residentialCapacity < 0
                || shelterCapacity < residentialCapacity) {

            throw new IllegalArgumentException(
                    "Invalid occupancy capacity."
            );
        }

        this.residentialCapacity = residentialCapacity;
        this.shelterCapacity = shelterCapacity;
    }

    public int getResidentialCapacity() {
        return residentialCapacity;
    }

    public int getShelterCapacity() {
        return shelterCapacity;
    }

    public int getResidentCount() {
        return residents.size();
    }

    public int getTemporaryOccupantCount() {
        return temporaryOccupants.size();
    }

    public int getTotalOccupancy() {
        return residents.size()
                + temporaryOccupants.size();
    }

    public int getAvailableResidentialSpaces() {

        return Math.max(0, Math.min(
                residentialCapacity - residents.size(),
                shelterCapacity - getTotalOccupancy()
        ));
    }

    public int getAvailableShelterSpaces() {

        return Math.max(
                0,
                shelterCapacity - getTotalOccupancy()
        );
    }

    public boolean hasResident(long agentId) {
        return residents.contains(agentId);
    }

    public boolean hasTemporaryOccupant(long agentId) {
        return temporaryOccupants.contains(agentId);
    }

    public boolean canAddResident(long agentId) {

        if (residents.contains(agentId)) {
            return true;
        }

        if (residents.size() >= residentialCapacity) {
            return false;
        }

        return temporaryOccupants.contains(agentId)
                || getAvailableShelterSpaces() > 0;
    }

    public boolean canAddTemporaryOccupant(long agentId) {

        return residents.contains(agentId)
                || temporaryOccupants.contains(agentId)
                || getAvailableShelterSpaces() > 0;
    }

    public boolean addResident(long agentId) {

        if (!canAddResident(agentId)) {
            return false;
        }

        temporaryOccupants.remove(agentId);
        residents.add(agentId);

        return true;
    }

    public boolean addTemporaryOccupant(long agentId) {

        if (!canAddTemporaryOccupant(agentId)) {
            return false;
        }

        if (!residents.contains(agentId)) {
            temporaryOccupants.add(agentId);
        }

        return true;
    }

    public void removeResident(long agentId) {
        residents.remove(agentId);
    }

    public void removeTemporaryOccupant(long agentId) {
        temporaryOccupants.remove(agentId);
    }

    public Set<Long> getResidents() {
        return Set.copyOf(residents);
    }

    public Set<Long> getTemporaryOccupants() {
        return Set.copyOf(temporaryOccupants);
    }
}
