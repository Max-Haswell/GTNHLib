package com.gtnewhorizon.gtnhlib.noise;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class OctavesSamplerTest {

    /** Simplex noise is 0 at the corners of its grid, so layers that line up are all 0 at (0, 0) */
    @Test
    void simplexLayersDoNotLineUp() {
        for (long seed = 0; seed < 20; seed++) {
            OctavesSampler noise = new OctavesSampler(new Random(seed), 4);
            assertNotEquals(0, noise.sample(0, 0), 1e-6, "2D, seed " + seed);
            assertNotEquals(0, noise.sample(0, 0, 0), 1e-6, "3D, seed " + seed);
        }
    }

    private static final NoiseSampler CONSTANT_ONE = new NoiseSampler() {

        @Override
        public double sample(double x, double y) {
            return 1;
        }

        @Override
        public double sample(double x, double y, double z) {
            return 1;
        }
    };

    @Test
    void mismatchedArrayLengthsAreRejected() {
        NoiseSampler[] samplers = { CONSTANT_ONE };
        assertThrows(
                IllegalArgumentException.class,
                () -> new OctavesSampler(samplers, new double[0], new double[1]));
        assertThrows(
                IllegalArgumentException.class,
                () -> new OctavesSampler(samplers, new double[1], new double[0]));
    }

    @Test
    void nullArraysAreRejected() {
        NoiseSampler[] samplers = { CONSTANT_ONE };
        assertThrows(
                NullPointerException.class,
                () -> new OctavesSampler(null, new double[1], new double[1]));
        assertThrows(
                NullPointerException.class,
                () -> new OctavesSampler(samplers, null, new double[1]));
        assertThrows(
                NullPointerException.class,
                () -> new OctavesSampler(samplers, new double[1], null));
    }

    @Test
    void zeroAmplitudesSampleAsSilenceInsteadOfNaN() {
        OctavesSampler noise = new OctavesSampler(
                new NoiseSampler[] { CONSTANT_ONE },
                new double[] { 0 },
                new double[] { 1 });
        assertEquals(0, noise.sample(3, 4), 0);
        assertEquals(0, noise.sample(3, 4, 5), 0);
    }

    @Test
    void negativeOctaveCountIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new OctavesSampler(new Random(0), -1));
    }

    @Test
    void amplitudesAreNormalized() {
        OctavesSampler noise = new OctavesSampler(
                new NoiseSampler[] { CONSTANT_ONE, CONSTANT_ONE },
                new double[] { 3, 1 },
                new double[] { 1, 7 });
        // (1 * 3/4) + (1 * 1/4) = 1 regardless of the scales
        assertTrue(Math.abs(noise.sample(2, 9) - 1) < 1e-12);
    }
}
