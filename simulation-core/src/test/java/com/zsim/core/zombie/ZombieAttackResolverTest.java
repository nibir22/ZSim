package com.zsim.core.zombie;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ZombieAttackResolverTest {

    @Test
    void walkerCanMiss() {

        assertEquals(
                ZombieAttackOutcome.MISSED,
                ZombieAttackResolver.resolve(
                        ZombieVariant.WALKER,
                        fixedRandom(0.10)
                )
        );
    }

    @Test
    void walkerCanCauseNonInfectiousInjury() {

        assertEquals(
                ZombieAttackOutcome.INJURY,
                ZombieAttackResolver.resolve(
                        ZombieVariant.WALKER,
                        fixedRandom(0.50)
                )
        );
    }

    @Test
    void walkerCanBite() {

        assertEquals(
                ZombieAttackOutcome.BITE,
                ZombieAttackResolver.resolve(
                        ZombieVariant.WALKER,
                        fixedRandom(0.90)
                )
        );
    }

    @Test
    void alphaCanMiss() {

        assertEquals(
                ZombieAttackOutcome.MISSED,
                ZombieAttackResolver.resolve(
                        ZombieVariant.ALPHA,
                        fixedRandom(0.05)
                )
        );
    }

    @Test
    void alphaHasDifferentOutcomeDistribution() {

        Random walkerRandom = new Random(12345);
        Random alphaRandom = new Random(12345);

        int walkerHits = 0;
        int alphaHits = 0;

        for (int i = 0; i < 10000; i++) {

            if (ZombieAttackResolver.resolve(
                    ZombieVariant.WALKER,
                    walkerRandom
            ) != ZombieAttackOutcome.MISSED) {

                walkerHits++;
            }

            if (ZombieAttackResolver.resolve(
                    ZombieVariant.ALPHA,
                    alphaRandom
            ) != ZombieAttackOutcome.MISSED) {

                alphaHits++;
            }
        }

        assertTrue(alphaHits > walkerHits);
    }

    @Test
    void outcomesAreReproducible() {

        Random first = new Random(42);
        Random second = new Random(42);

        for (int i = 0; i < 100; i++) {

            assertEquals(
                    ZombieAttackResolver.resolve(
                            ZombieVariant.WALKER,
                            first
                    ),
                    ZombieAttackResolver.resolve(
                            ZombieVariant.WALKER,
                            second
                    )
            );
        }
    }

    private Random fixedRandom(double value) {

        return new Random() {

            @Override
            public double nextDouble() {

                return value;
            }
        };
    }
}
