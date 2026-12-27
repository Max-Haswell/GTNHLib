package com.gtnewhorizon.gtnhlib.client.model;

import java.util.Random;

import it.unimi.dsi.fastutil.objects.ObjectList;

/// A simple wrapper for any object, adding a weight. Also provides a helper for selecting from a weighted list.
public final class Weighted<T> {

    private final T thing;
    private final int weight;

    public Weighted(T thing, int weight) {
        this.thing = thing;
        this.weight = weight;
    }

    /** Selects an entry by weight. Zero weights are skipped; at least one positive weight is required. */
    public static <T> T selectOne(ObjectList<Weighted<T>> heavyThings, Random rand) {
        long maxWeight = 0;
        for (var v : heavyThings) {
            if (v == null || v.weight() < 0) throw new IllegalArgumentException("Weights must be non-negative");
            maxWeight += v.weight();
        }
        if (maxWeight == 0) throw new IllegalArgumentException("At least one weight must be positive");

        final long selector = (maxWeight <= Integer.MAX_VALUE ? rand.nextInt((int) maxWeight)
                : nextLong(rand, maxWeight)) + 1;
        long weight = 0;
        for (var v : heavyThings) {
            weight += v.weight();
            if (selector <= weight) return v.thing();
        }

        throw new IllegalStateException("Randomly selected beyond the list!");
    }

    private static long nextLong(Random rand, long bound) {
        long bits;
        long value;
        do {
            bits = rand.nextLong() >>> 1;
            value = bits % bound;
        } while (bits - value + (bound - 1) < 0L);
        return value;
    }

    public T thing() {
        return thing;
    }

    public int weight() {
        return weight;
    }
}
