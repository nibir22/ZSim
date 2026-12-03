package com.zsim.core.zombie;

import java.util.Random;

public final class ZombieVariantSelector {

    public static final double ALPHA_PROBABILITY = 0.03;

    public static final double SPRINTER_PROBABILITY =
            ALPHA_PROBABILITY;

    private ZombieVariantSelector() {
    }

    public static ZombieVariant select(
            boolean patientZero,
            Random random
    ) {

        if (patientZero) {
            return ZombieVariant.ALPHA;
        }

        return random.nextDouble() < ALPHA_PROBABILITY
                ? ZombieVariant.ALPHA
                : ZombieVariant.WALKER;
    }

    public static double generateSpeed(
            ZombieVariant variant,
            Random random
    ) {

        return variant.getMinimumSpeed()
                + random.nextDouble()
                * (variant.getMaximumSpeed()
                - variant.getMinimumSpeed());
    }
}
