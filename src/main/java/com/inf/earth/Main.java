package com.inf.earth;

import java.io.IOException;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.inf.earth.config.EarthConfig;
import com.inf.earth.config.ExportConfig;
import com.inf.earth.config.FbmDetailConfig;
import com.inf.earth.export.ExportFormat;

public class Main {
    private static final Logger logger = LoggerFactory.getLogger("Earth");
    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern(
            "yyyy-MM-dd HH:mm:ss.SSS G", Locale.ENGLISH);

    public static void main(String[] args) throws IOException {
        String output = System.getProperty("output");
        if (output == null || output.isBlank()) {
            throw new IllegalArgumentException("Specify the export file path with -Doutput=<path>");
        }
        Path outputPath = Path.of(output);
        long seed = readSeed();
        ExportFormat format = readFormat();

        logger.info(ZonedDateTime.now().format(formatter));
        logger.info("Seed: %d".formatted(seed));

        EarthConfig earth = EarthConfig.supercontinent50c50(seed)
                .addDetailLayer(
                        FbmDetailConfig.builder()
                                .baseFreq(4.0)
                                .octaves(5)
                                .lacunarity(2.0)
                                .gain(0.5)
                                .amplitude(0.015)
                                .shoreTransition(0.02)
                                .build())
                .addDetailLayer(
                        FbmDetailConfig.builder()
                                .baseFreq(12.0)
                                .octaves(4)
                                .lacunarity(2.0)
                                .gain(0.5)
                                .amplitude(0.005)
                                .shoreTransition(0.0)
                                .build())
                .addDetailLayer(
                        FbmDetailConfig.builder()
                                .baseFreq(30.0)
                                .octaves(3)
                                .lacunarity(2.0)
                                .gain(0.5)
                                .amplitude(0.002)
                                .shoreTransition(0.0)
                                .build())
                .exportConfig(
                        ExportConfig.builder()
                                .lonSteps(4096)
                                .latSteps(2048)
                                .radius(1.0)
                                .heightScale(0.025)
                                .format(format)
                                .build())
                .build();
        logger.info(earth.toParameterSummary());
        earth.generate(outputPath);
    }

    private static long readSeed() {
        String seed = System.getProperty("seed");
        if (seed == null) {
            return System.currentTimeMillis();
        }
        try {
            return Long.parseLong(seed);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("-Dseed must be a signed 64-bit integer: " + seed, e);
        }
    }

    private static ExportFormat readFormat() {
        String format = System.getProperty("format", "obj");
        try {
            return ExportFormat.valueOf(format.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("-Dformat must be obj or ply: " + format, e);
        }
    }
}
