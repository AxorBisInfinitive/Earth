package com.inf.earth.config;

import com.inf.earth.export.ExportFormat;

public record ExportConfig(
                int lonSteps,
                int latSteps,
                double radius,
                double heightScale,
                String name,
                ExportFormat format) {

        public ExportConfig {
                if (format == null) {
                        throw new IllegalArgumentException("Export format is required");
                }
        }

        public static Builder builder() {
                return new Builder();
        }

        public static class Builder {
                private int lonSteps = 512;
                private int latSteps = 256;
                private double radius = 1.0;
                private double heightScale = 0.01;
                private String name = "earth";
                private ExportFormat format = ExportFormat.OBJ;

                public Builder lonSteps(int v) {
                        this.lonSteps = v;
                        return this;
                }

                public Builder latSteps(int v) {
                        this.latSteps = v;
                        return this;
                }

                public Builder radius(double v) {
                        this.radius = v;
                        return this;
                }

                public Builder heightScale(double v) {
                        this.heightScale = v;
                        return this;
                }

                public Builder name(String v) {
                        this.name = v;
                        return this;
                }

                public Builder format(ExportFormat v) {
                        this.format = v;
                        return this;
                }

                public ExportConfig build() {
                        return new ExportConfig(lonSteps, latSteps, radius, heightScale, name, format);
                }
        }

        public static ExportConfig zero() {
                return new ExportConfig(
                                0,
                                0,
                                0,
                                0,
                                "earth",
                                ExportFormat.OBJ);
        }
}
