package com.inf.earth.export;

import com.inf.earth.math.HeightFunction;

import java.io.IOException;
import java.nio.file.Path;

public class PlanetObjExporter {
    private final PlanetExporter exporter;

    public PlanetObjExporter(
            HeightFunction heightFunc,
            int lonSteps,
            int latSteps,
            double radius,
            double heightScale) {
        this.exporter = new PlanetExporter(heightFunc, lonSteps, latSteps, radius, heightScale);
    }

    public void export(Path objPath) throws IOException {
        exporter.export(objPath, ExportFormat.OBJ);
    }
}
