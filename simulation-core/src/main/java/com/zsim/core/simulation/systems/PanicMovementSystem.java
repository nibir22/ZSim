package com.zsim.core.simulation.systems;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;

import java.util.List;

public final class PanicMovementSystem {

    public void update(
            List<Entity> humans,
            long time
    ) {

        for (Entity human : humans) {

            PsychologyComponent psychology = human
                    .getComponent(PsychologyComponent.class)
                    .orElse(null);

            if (psychology == null
                    || !psychology.isFrozen(time)) {

                continue;
            }

            boolean alive = human
                    .getComponent(HealthComponent.class)
                    .map(HealthComponent::isAlive)
                    .orElse(false);

            boolean fleeing = human
                    .getComponent(ThreatComponent.class)
                    .map(ThreatComponent::isActivelyFleeing)
                    .orElse(false);

            boolean fighting = human
                    .getComponent(CombatComponent.class)
                    .map(CombatComponent::isFighting)
                    .orElse(false);

            if (!alive || !fleeing || fighting) {

                continue;
            }

            human.getComponent(MovementComponent.class)
                    .ifPresent(
                            MovementComponent::clearDestination
                    );

            human.getComponent(NavigationComponent.class)
                    .ifPresent(
                            NavigationComponent::clear
                    );
        }
    }
}
