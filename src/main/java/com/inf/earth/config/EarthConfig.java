package com.inf.earth.config;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.inf.earth.export.PlanetExporter;
import com.inf.earth.math.HeightFunction;
import com.inf.earth.math.Spherical;
import com.inf.earth.tectonic.FbmDetailFunction;
import com.inf.earth.tectonic.FractalWarpedHeightFunction;

public class EarthConfig {
    private final long seed;
    private final double kernelRadius;

    private final FractalWarpedConfig baseLayer;
    private final List<FbmDetailConfig> detailLayers;
    private final ExportConfig exportConfig;

    private static final Logger logger = LoggerFactory.getLogger(EarthConfig.class);

    private EarthConfig(Builder builder) {
        this.seed = builder.seed;
        this.kernelRadius = builder.kernelRadius;
        this.baseLayer = builder.baseLayer;
        this.detailLayers = List.copyOf(builder.detailLayers);
        this.exportConfig = builder.exportConfig;
    }

    public void generate() {
        Spherical spherical = new Spherical(seed, kernelRadius);

        HeightFunction terrain = buildHeightFunction(spherical);

        PlanetExporter exporter = new PlanetExporter(
                terrain,
                exportConfig.lonSteps(),
                exportConfig.latSteps(),
                exportConfig.radius(),
                exportConfig.heightScale());
        try {
            String full = "%s.%s".formatted(exportConfig.name(), exportConfig.format());
            exporter.export(Path.of(full), exportConfig.format());
            logger.info("Export succeeded: {}", exportConfig.name());
        } catch (IOException error) {
            logger.error("Export failed: {}", exportConfig.name(), error);
        }
    }

    private HeightFunction buildHeightFunction(Spherical spherical) {
        HeightFunction current = new FractalWarpedHeightFunction(
                spherical,
                baseLayer.warpBaseFreq(),
                baseLayer.warpOctaves(),
                baseLayer.warpLacunarity(),
                baseLayer.warpGain(),
                baseLayer.warpStrength(),
                baseLayer.noiseFreq(),
                baseLayer.seaLevelNoise(),
                baseLayer.transition(),
                baseLayer.oceanDepth(),
                baseLayer.landMax());

        for (FbmDetailConfig detail : detailLayers) {
            current = new FbmDetailFunction(
                    spherical,
                    current,
                    detail.baseFreq(),
                    detail.octaves(),
                    detail.lacunarity(),
                    detail.gain(),
                    detail.amplitude(),
                    detail.shoreTransition());
        }
        return current;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private long seed = System.currentTimeMillis();
        private double kernelRadius = 1.0;

        private FractalWarpedConfig baseLayer = new FractalWarpedConfig.Builder().build();
        private List<FbmDetailConfig> detailLayers = new ArrayList<>();
        private ExportConfig exportConfig = new ExportConfig.Builder().build();

        public Builder seed(long v) {
            this.seed = v;
            return this;
        }

        public Builder kernelRadius(double v) {
            this.kernelRadius = v;
            return this;
        }

        public Builder baseLayer(FractalWarpedConfig v) {
            this.baseLayer = v;
            return this;
        }

        public Builder addDetailLayer(FbmDetailConfig v) {
            this.detailLayers.add(v);
            return this;
        }

        public Builder exportConfig(ExportConfig v) {
            this.exportConfig = v;
            return this;
        }

        public EarthConfig build() {
            return new EarthConfig(this);
        }
    }

    public String toParameterSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("========== Earth Parameters ==========\n");
        sb.append(String.format("Seed:            %d\n", seed));
        sb.append(String.format("Kernel Radius:   %.2f\n", kernelRadius));
        sb.append("\n--- Base Layer (Fractal Warped) ---\n");
        sb.append(String.format("  warpBaseFreq:     %.4f\n", baseLayer.warpBaseFreq()));
        sb.append(String.format("  warpOctaves:      %d\n", baseLayer.warpOctaves()));
        sb.append(String.format("  warpLacunarity:   %.4f\n", baseLayer.warpLacunarity()));
        sb.append(String.format("  warpGain:         %.4f\n", baseLayer.warpGain()));
        sb.append(String.format("  warpStrength:     %.4f\n", baseLayer.warpStrength()));
        sb.append(String.format("  noiseFreq:        %.4f\n", baseLayer.noiseFreq()));
        sb.append(String.format("  seaLevelNoise:    %.4f\n", baseLayer.seaLevelNoise()));
        sb.append(String.format("  transition:       %.4f\n", baseLayer.transition()));
        sb.append(String.format("  oceanDepth:       %.4f\n", baseLayer.oceanDepth()));
        sb.append(String.format("  landMax:          %.4f\n", baseLayer.landMax()));

        if (!detailLayers.isEmpty()) {
            sb.append("\n--- Detail Layers (Fbm) ---\n");
            for (int i = 0; i < detailLayers.size(); i++) {
                FbmDetailConfig d = detailLayers.get(i);
                sb.append(String.format("  Layer %d:\n", i + 1));
                sb.append(String.format("    baseFreq:         %.4f\n", d.baseFreq()));
                sb.append(String.format("    octaves:          %d\n", d.octaves()));
                sb.append(String.format("    lacunarity:       %.4f\n", d.lacunarity()));
                sb.append(String.format("    gain:             %.4f\n", d.gain()));
                sb.append(String.format("    amplitude:        %.4f\n", d.amplitude()));
                sb.append(String.format("    shoreTransition:  %.4f\n", d.shoreTransition()));
            }
        } else {
            sb.append("\n--- No Detail Layers ---\n");
        }

        sb.append("\n--- Export Settings ---\n");
        sb.append(String.format("  lonSteps:        %d\n", exportConfig.lonSteps()));
        sb.append(String.format("  latSteps:        %d\n", exportConfig.latSteps()));
        sb.append(String.format("  radius:          %.4f\n", exportConfig.radius()));
        sb.append(String.format("  heightScale:     %.4f\n", exportConfig.heightScale()));
        sb.append(String.format("  name:            %s\n", exportConfig.name()));
        sb.append(String.format("  format:          %s\n", exportConfig.format()));
        sb.append("========================================");
        return sb.toString();
    }

    public static Builder supercontinent50c50(long seed) {
        return EarthConfig.builder()
                .seed(seed)
                .kernelRadius(1.0)
                .baseLayer(
                        FractalWarpedConfig.builder()
                                .warpBaseFreq(0.6)
                                .warpOctaves(2)
                                .warpLacunarity(2.0)
                                .warpGain(0.35)
                                .warpStrength(0.015)
                                .noiseFreq(0.45)
                                .seaLevelNoise(1.5)
                                .transition(3.0)
                                .oceanDepth(-0.3)
                                .landMax(0.15)
                                .build())
                .addDetailLayer(
                        FbmDetailConfig.builder()
                                .baseFreq(1.2)
                                .octaves(4)
                                .lacunarity(2.0)
                                .gain(0.5)
                                .amplitude(0.03)
                                .shoreTransition(0.05)
                                .build())
                .exportConfig(
                        ExportConfig.builder()
                                .lonSteps(512)
                                .latSteps(256)
                                .radius(1.0)
                                .heightScale(0.015)
                                .name("earth.obj")
                                .build());
    }
}