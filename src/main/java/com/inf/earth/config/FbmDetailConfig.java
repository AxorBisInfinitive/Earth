package com.inf.earth.config;

public record FbmDetailConfig(
                double baseFreq,
                int octaves,
                double lacunarity,
                double gain,
                double amplitude,
                double shoreTransition) {

        public static Builder builder() {
                return new Builder();
        }

        public static class Builder {
                private double baseFreq = 3.0;
                private int octaves = 6;
                private double lacunarity = 2.0;
                private double gain = 0.5;
                private double amplitude = 0.04;
                private double shoreTransition = 0.01;

                public Builder baseFreq(double v) {
                        this.baseFreq = v;
                        return this;
                }

                public Builder octaves(int v) {
                        this.octaves = v;
                        return this;
                }

                public Builder lacunarity(double v) {
                        this.lacunarity = v;
                        return this;
                }

                public Builder gain(double v) {
                        this.gain = v;
                        return this;
                }

                public Builder amplitude(double v) {
                        this.amplitude = v;
                        return this;
                }

                public Builder shoreTransition(double v) {
                        this.shoreTransition = v;
                        return this;
                }

                public FbmDetailConfig build() {
                        return new FbmDetailConfig(
                                        baseFreq,
                                        octaves,
                                        lacunarity,
                                        gain,
                                        amplitude,
                                        shoreTransition);
                }
        }

        public static FbmDetailConfig zero() {
                return new FbmDetailConfig(
                                0,
                                0,
                                0,
                                0,
                                0,
                                0);
        }
}