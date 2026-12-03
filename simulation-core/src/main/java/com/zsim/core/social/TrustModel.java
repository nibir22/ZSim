package com.zsim.core.social;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.personality.PersonalityAttribute;

public final class TrustModel {

    private TrustModel() {
    }

    public static TrustComponent getOrCreate(
            Entity human
    ) {

        return human
                .getComponent(TrustComponent.class)
                .orElseGet(() -> {

                    var trust = new TrustComponent();

                    human.addComponent(trust);

                    return trust;
                });
    }

    public static double initialTrust(
            Entity observer,
            long targetId
    ) {

        double personalityTrust = personality(
                observer,
                PersonalityAttribute.TRUST
        );

        double baseline = 2.5
                + personalityTrust * 4;

        RelationshipComponent relationships =
                observer.getComponent(
                        RelationshipComponent.class
                ).orElse(null);

        if (relationships != null) {

            for (var relationship :
                    relationships.getRelationships()) {

                if (relationship.getTargetId()
                        != targetId) {

                    continue;
                }

                double affinity =
                        relationship.getAffinity();

                double modifier = switch (
                        relationship.getType().name()) {

                    case "PARTNER",
                         "PARENT",
                         "CHILD" -> 2.5;

                    case "SIBLING",
                         "GRANDPARENT",
                         "GRANDCHILD" -> 1.8;

                    case "FRIEND" -> 1.2;

                    case "ROOMMATE",
                         "COLLEAGUE" -> 0.6;

                    default -> 0;
                };

                baseline += modifier
                        + (affinity - 0.5) * 2;

                break;
            }
        }

        return Math.max(
                1, Math.min(9.5, baseline)
        );
    }

    public static double getTrust(
            Entity observer,
            long targetId
    ) {

        double initial = initialTrust(
                observer, targetId
        );

        return observer
                .getComponent(TrustComponent.class)
                .map(trust ->
                        trust.getTrust(targetId, initial))
                .orElse(initial);
    }

    public static TrustComponent.TrustEvent record(
            Entity observer,
            long targetId,
            TrustEventType type,
            long time,
            String reason
    ) {

        if (observer.getId() == targetId) {

            throw new IllegalArgumentException(
                    "An agent cannot record trust in itself."
            );
        }

        double current = getTrust(
                observer, targetId
        );

        double amount = switch (type) {

            case SHARED_WARNING -> 0.2;

            case SHARED_FOOD,
                 SHARED_WATER -> 0.3;

            case MEDICAL_ASSISTANCE -> 0.7;

            case PROTECTION -> 1.0;

            case FAMILY_REUNION -> 0.25;

            case FAIR_TRADE -> 0.2;

            case SHARED_SURVIVAL -> 0.1;

            case BROKEN_PROMISE -> -0.8;

            case THEFT -> -2.0;

            case BETRAYAL -> -4.0;
        };

        if (amount > 0) {

            double remaining =
                    Math.max(0.1, (10 - current) / 5);

            amount *= Math.min(1, remaining);

        } else {

            double resilience = personality(
                    observer,
                    PersonalityAttribute.RESILIENCE
            );

            amount *= 1.2 - resilience * 0.4;
        }

        return getOrCreate(observer).change(
                targetId,
                initialTrust(observer, targetId),
                amount,
                type,
                time,
                reason
        );
    }

    private static double personality(
            Entity human,
            PersonalityAttribute attribute
    ) {

        return human
                .getComponent(PersonalityComponent.class)
                .map(value -> value.get(attribute))
                .orElse(0.5);
    }
}
