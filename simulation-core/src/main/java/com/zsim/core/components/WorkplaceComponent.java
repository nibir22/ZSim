package com.zsim.core.components;

import java.util.LinkedHashSet;
import java.util.Set;

public final class WorkplaceComponent implements Component {

    private final int capacity;

    private final Set<Long> employees =
            new LinkedHashSet<>();

    public WorkplaceComponent(int capacity) {

        if (capacity < 0) {
            throw new IllegalArgumentException(
                    "Workplace capacity cannot be negative."
            );
        }

        this.capacity = capacity;
    }

    public boolean addEmployee(long agentId) {

        if (employees.contains(agentId)) {
            return true;
        }

        if (employees.size() >= capacity) {
            return false;
        }

        return employees.add(agentId);
    }

    public void removeEmployee(long agentId) {
        employees.remove(agentId);
    }

    public int getCapacity() {
        return capacity;
    }

    public int getEmployeeCount() {
        return employees.size();
    }

    public int getAvailablePositions() {
        return capacity - employees.size();
    }

    public Set<Long> getEmployees() {
        return Set.copyOf(employees);
    }
}
