package com.zsim.core.generation;

import java.util.Objects;
import java.util.Random;

public final class SeedManager {

    private final long masterSeed;

    public SeedManager(long masterSeed) {
        this.masterSeed = masterSeed;
    }

    public long getMasterSeed() {
        return masterSeed;
    }

    public long deriveSeed(String namespace) {
        Objects.requireNonNull(namespace);

        long hash = masterSeed;

        for (int i = 0; i < namespace.length(); i++) {
            hash = 31 * hash + namespace.charAt(i);
        }

        return mix(hash);
    }

    public Random createRandom(String namespace) {
        return new Random(deriveSeed(namespace));
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30))
                * 0xbf58476d1ce4e5b9L;

        value = (value ^ (value >>> 27))
                * 0x94d049bb133111ebL;

        return value ^ (value >>> 31);
    }
}