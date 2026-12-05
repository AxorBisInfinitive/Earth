package com.inf.earth.tectonic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inf.earth.config.FbmDetailConfig;
import com.inf.earth.math.Spherical;
import org.junit.jupiter.api.Test;

class TerrainHeightTest {
    @Test
    void zeroOctavesPreserveBaseHeightEvenIfAmplitudeIsNonzero() {
        FbmDetailConfig zero = FbmDetailConfig.zero();
        Spherical noise = new Spherical(0, 1.0);
        FbmDetailFunction empty = new FbmDetailFunction(noise, (x, y, z) -> 0.1, zero.baseFreq(),
                zero.octaves(), zero.lacunarity(), zero.gain(), zero.amplitude(), zero.shoreTransition());
        FbmDetailFunction zeroOctaves = new FbmDetailFunction(noise, (x, y, z) -> 0.1,
                1.0, 0, 2.0, 0.5, 1.0, 0.01);

        assertEquals(0.1, empty.evaluate(1, 0, 0));
        assertEquals(0.1, zeroOctaves.evaluate(1, 0, 0));
    }

    @Test
    void baseTerrainHonorsAsymmetricBoundsAndKeepsSeaLevelAtZero() {
        FractalWarpedHeightFunction base = terrainWithBounds(-0.3, 0.15);

        assertEquals(-0.3, base.evaluate(-1, 0, 0));
        assertEquals(0.15, base.evaluate(1, 0, 0));
        assertEquals(0.0, base.evaluate(0, 1, 0));
        assertTrue(base.evaluate(-0.2, 1, 0) < 0.0);
        assertTrue(base.evaluate(0.2, 1, 0) > 0.0);
    }

    @Test
    void baseTerrainStaysWithinBoundsThatDoNotIncludeZero() {
        FractalWarpedHeightFunction base = terrainWithBounds(0.2, 0.6);

        assertEquals(0.2, base.evaluate(-1, 0, 0));
        assertEquals(0.6, base.evaluate(1, 0, 0));
        assertEquals(0.4, base.evaluate(0, 1, 0));
    }

    @Test
    void positiveCoastTransitionWorksEvenWhenItsEndpointsRoundTogether() {
        Spherical noise = new Spherical(0, 1.0);
        double seaLevel = noise.spherical(1.0, 0.0, 0.0, 0.45);
        double transition = Math.ulp(seaLevel) / 4;
        assertEquals(seaLevel, seaLevel - transition);
        assertEquals(seaLevel, seaLevel + transition);
        FractalWarpedHeightFunction base = new FractalWarpedHeightFunction(noise, 0.6, 2, 2.0, 0.35, 0.0,
                0.45, seaLevel, transition, -0.3, 0.15);

        assertEquals(0.0, base.evaluate(1, 0, 0));
        assertEquals(0.15, base.evaluate(-1, 0, 0));
    }

    @Test
    void wideDetailTransitionPreservesTheSeaLevelMidpoint() {
        Spherical noise = new Spherical(0, 1.0);
        FbmDetailFunction detail = new FbmDetailFunction(noise, (x, y, z) -> 0.0,
                0.45, 1, 2.0, 0.5, 0.01, Double.MAX_VALUE);
        double sampled = noise.fbm(1, 0, 0, 0.45, 1, 2.0, 0.5);

        assertTrue(sampled != 0.0);
        assertEquals(sampled * 0.5 * 0.01, detail.evaluate(1, 0, 0));
    }

    private static FractalWarpedHeightFunction terrainWithBounds(double oceanDepth, double landMax) {
        Spherical noise = new Spherical(0, 1.0) {
            @Override
            public double warpedSphericalFbm(double x, double y, double z, double warpBaseFreq,
                    int warpOctaves, double warpLacunarity, double warpGain, double warpStrength, double noiseFreq) {
                return x;
            }
        };
        return new FractalWarpedHeightFunction(noise, 0.6, 2, 2.0, 0.35, 0.015,
                0.45, 0.0, 0.5, oceanDepth, landMax);
    }
}
