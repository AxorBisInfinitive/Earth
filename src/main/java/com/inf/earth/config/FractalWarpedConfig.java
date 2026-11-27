package com.inf.earth.config;

public record FractalWarpedConfig(
                double warpBaseFreq,
                int warpOctaves,
                double warpLacunarity,
                double warpGain,
                double warpStrength,
                double noiseFreq,
                double seaLevelNoise,
                double transition,
                double oceanDepth,
                double landMax) {
        public static Builder builder() {
                return new Builder();
        }

        public static class Builder {
                private double warpBaseFreq = 1.5;
                private int warpOctaves = 3;
                private double warpLacunarity = 2.0;
                private double warpGain = 0.5;
                private double warpStrength = 0.05;
                private double noiseFreq = 0.9;
                private double seaLevelNoise = 5.0;
                private double transition = 1.5;
                private double oceanDepth = -0.5;
                private double landMax = 0.3;

                public Builder warpBaseFreq(double v) {
                        this.warpBaseFreq = v;
                        return this;
                }

                public Builder warpOctaves(int v) {
                        this.warpOctaves = v;
                        return this;
                }

                public Builder warpLacunarity(double v) {
                        this.warpLacunarity = v;
                        return this;
                }

                public Builder warpGain(double v) {
                        this.warpGain = v;
                        return this;
                }

                public Builder warpStrength(double v) {
                        this.warpStrength = v;
                        return this;
                }

                public Builder noiseFreq(double v) {
                        this.noiseFreq = v;
                        return this;
                }

                public Builder seaLevelNoise(double v) {
                        this.seaLevelNoise = v;
                        return this;
                }

                public Builder transition(double v) {
                        this.transition = v;
                        return this;
                }

                public Builder oceanDepth(double v) {
                        this.oceanDepth = v;
                        return this;
                }

                public Builder landMax(double v) {
                        this.landMax = v;
                        return this;
                }

                public FractalWarpedConfig build() {
                        return new FractalWarpedConfig(
                                        warpBaseFreq,
                                        warpOctaves,
                                        warpLacunarity,
                                        warpGain,
                                        warpStrength,
                                        noiseFreq,
                                        seaLevelNoise,
                                        transition,
                                        oceanDepth,
                                        landMax);
                }
        }

        public static FractalWarpedConfig zero() {
                return new FractalWarpedConfig(
                                0,
                                0,
                                0,
                                0,
                                0,
                                0,
                                0,
                                0,
                                0,
                                0);
        }
}