package com.zsim.core.zombie;

import java.util.Random;

public final class ZombieAttackResolver {

    private ZombieAttackResolver() {
    }

    public static ZombieAttackOutcome resolve(
            ZombieVariant variant,
            Random random
    ) {

        double roll = random.nextDouble();

        double missProbability =
                variant == ZombieVariant.ALPHA
                        ? 0.15 : 0.40;

        double injuryProbability =
                variant == ZombieVariant.ALPHA
                        ? 0.40 : 0.35;

        if (roll < missProbability) {

            return ZombieAttackOutcome.MISSED;
        }

        if (roll < missProbability + injuryProbability) {

            return ZombieAttackOutcome.INJURY;
        }

        return ZombieAttackOutcome.BITE;
    }
}
