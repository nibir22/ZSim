package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.schedule.ActivityType;

import java.util.List;

public final class OutbreakAwarenessSystem {

    public void update(
            List<Entity> humans,
            long time
    ) {

        for (Entity human : humans) {

            if (human.hasComponent(
                    OutbreakAwarenessComponent.class
            )) {
                continue;
            }

            ThreatComponent threat = human
                    .getComponent(ThreatComponent.class)
                    .orElse(null);

            boolean encounteredZombie =
                    threat != null
                    && (threat.isFleeing()
                    || !threat.getMemories().isEmpty());

            boolean bitten = human
                    .getComponent(InfectionComponent.class)
                    .map(infection ->
                            infection.getSourceId().isPresent())
                    .orElse(false);

            if ((!encounteredZombie && !bitten) || !human.getComponent(HealthComponent.class)
                    .map(HealthComponent::isAlive).orElse(false)) {
                continue;
            }

            String reason = encounteredZombie
                    ? "Encountered a zombie"
                    : "Attacked by a zombie";

            human.addComponent(
                    new OutbreakAwarenessComponent(
                            time,
                            reason
                    )
            );

            human.getComponent(LeisureComponent.class)
                    .ifPresent(LeisureComponent::reset);

            human.getComponent(IndoorMovementComponent.class)
                    .ifPresent(IndoorMovementComponent::reset);

            // Never interrupt an active emergency escape.
            if (threat != null && threat.isFleeing()) {
                continue;
            }

            human.getComponent(MovementComponent.class)
                    .ifPresent(
                            MovementComponent::clearDestination
                    );

            human.getComponent(NavigationComponent.class)
                    .ifPresent(NavigationComponent::clear);

            human.getComponent(ActivityComponent.class)
                    .ifPresent(activity -> {

                        activity.setCurrentActivity(
                                ActivityType.IDLE
                        );

                        activity.setIntendedActivity(
                                ActivityType.IDLE
                        );
                    });
        }
    }
}
