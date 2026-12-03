package com.zsim.core.components;

import com.zsim.core.world.buildings.BuildingOpening;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public final class BuildingOpeningsComponent
        implements Component {

    private final List<BuildingOpening> openings =
            new ArrayList<>();

    public void add(BuildingOpening opening) {

        if (getOpening(opening.getId()).isPresent()) {

            throw new IllegalArgumentException(
                    "Duplicate building opening ID."
            );
        }

        openings.add(opening);
    }

    public List<BuildingOpening> getOpenings() {

        return List.copyOf(openings);
    }

    public Optional<BuildingOpening> getOpening(int id) {

        return openings.stream()
                .filter(opening ->
                        opening.getId() == id)
                .findFirst();
    }

    public Optional<BuildingOpening> findNearest(
            double x,
            double y,
            Predicate<BuildingOpening> filter
    ) {

        return openings.stream()
                .filter(filter)
                .min(
                        Comparator
                                .comparingDouble(
                                        (BuildingOpening opening) ->
                                                opening.distanceTo(x, y)
                                )
                                .thenComparingInt(
                                        BuildingOpening::getId
                                )
                );
    }

    public long getDoorCount() {

        return openings.stream()
                .filter(opening ->
                        opening.getType().isDoor())
                .count();
    }

    public long getWindowCount() {

        return openings.stream()
                .filter(opening ->
                        !opening.getType().isDoor())
                .count();
    }

    public long getBarricadedCount() {

        return openings.stream()
                .filter(BuildingOpening::isBarricaded)
                .count();
    }

    public long getPassableCount() {

        return openings.stream()
                .filter(BuildingOpening::isPassable)
                .count();
    }

    public boolean hasPassableOpening() {

        return getPassableCount() > 0;
    }

    public boolean isFullyBarricaded() {

        return !openings.isEmpty()
                && getBarricadedCount() == openings.size();
    }
}
