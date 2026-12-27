package com.gtnewhorizon.gtnhlib.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.Test;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

class WeightedTest {

    @Test
    void selectsBoundariesAndSkipsZeroWeight() {
        ObjectArrayList<Weighted<String>> variants = variants(new Weighted<>("zero", 0), new Weighted<>("first", 2),
                new Weighted<>("second", 3));
        assertEquals("first", Weighted.selectOne(variants, new FixedRandom(0)));
        assertEquals("first", Weighted.selectOne(variants, new FixedRandom(1)));
        assertEquals("second", Weighted.selectOne(variants, new FixedRandom(2)));
        assertEquals("second", Weighted.selectOne(variants, new FixedRandom(4)));
    }

    @Test
    void rejectsEmptyAllZeroAndNegativeWeights() {
        assertThrows(IllegalArgumentException.class, () -> Weighted.selectOne(variants(), new FixedRandom(0)));
        assertThrows(IllegalArgumentException.class,
                () -> Weighted.selectOne(variants(new Weighted<>("zero", 0)), new FixedRandom(0)));
        assertThrows(IllegalArgumentException.class,
                () -> Weighted.selectOne(variants(new Weighted<>("first", 3), new Weighted<>("bad", -1)),
                        new FixedRandom(0)));
    }

    @Test
    void supportsTotalWeightAboveIntegerMax() {
        ObjectArrayList<Weighted<String>> variants = variants(new Weighted<>("first", Integer.MAX_VALUE),
                new Weighted<>("second", 2));
        assertEquals("first", Weighted.selectOne(variants, new FixedRandom(Integer.MAX_VALUE - 1L)));
        assertEquals("second", Weighted.selectOne(variants, new FixedRandom(Integer.MAX_VALUE)));
        assertEquals("second", Weighted.selectOne(variants, new FixedRandom(Integer.MAX_VALUE + 1L)));
    }

    @SafeVarargs
    private static ObjectArrayList<Weighted<String>> variants(Weighted<String>... values) {
        return new ObjectArrayList<>(Arrays.asList(values));
    }

    private static class FixedRandom extends Random {

        private final long value;

        FixedRandom(long value) {
            this.value = value;
        }

        @Override
        public int nextInt(int bound) {
            assertTrue(value >= 0 && value < bound);
            return (int) value;
        }

        @Override
        public long nextLong() {
            return value << 1;
        }
    }
}
