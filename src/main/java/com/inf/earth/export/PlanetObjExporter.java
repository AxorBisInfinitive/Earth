package com.inf.earth.export;

import java.io.IOException;
import java.io.BufferedWriter;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import java.util.ArrayList;

import com.inf.earth.math.HeightFunction;

public class PlanetObjExporter {
    private final HeightFunction heightFunc;
    private final int lonSteps;
    private final int latSteps;
    private final double radius;
    private final double heightScale;

    public PlanetObjExporter(
            HeightFunction heightFunc,
            int lonSteps,
            int latSteps,
            double radius,
            double heightScale) {
        this.heightFunc = heightFunc;
        this.lonSteps = lonSteps;
        this.latSteps = latSteps;
        this.radius = radius;
        this.heightScale = heightScale;
    }

    public void export(Path objPath) throws IOException {
        List<double[]> vertices = new ArrayList<>();
        List<double[]> texCoords = new ArrayList<>();
        List<int[]> faces = new ArrayList<>();

        int vertCount = 0;

        double thetaNorth = 0.0;
        double yNorth = Math.cos(thetaNorth);
        double xNorth = 0.0, zNorth = 0.0;
        double hNorth = heightFunc.evaluate(xNorth, yNorth, zNorth);
        double rNorth = radius + hNorth * heightScale;
        vertices.add(new double[] { rNorth * xNorth, rNorth * yNorth, rNorth * zNorth });
        texCoords.add(new double[] { 0.5, 0.0 });
        int northPoleIndex = vertCount++;

        int[] rowStartIndices = new int[latSteps + 1];
        rowStartIndices[0] = northPoleIndex;

        for (int i = 1; i < latSteps; i++) {
            rowStartIndices[i] = vertCount;
            double theta = Math.PI * i / latSteps;
            for (int j = 0; j <= lonSteps; j++) {
                double phi = 2 * Math.PI * j / lonSteps;
                double x = Math.sin(theta) * Math.cos(phi);
                double y = Math.cos(theta);
                double z = Math.sin(theta) * Math.sin(phi);
                double h = heightFunc.evaluate(x, y, z);
                double r = radius + h * heightScale;
                vertices.add(new double[] { r * x, r * y, r * z });
                texCoords.add(new double[] { (double) j / lonSteps, (double) i / latSteps });
                vertCount++;
            }
        }

        rowStartIndices[latSteps] = vertCount;
        double thetaSouth = Math.PI;
        double ySouth = Math.cos(thetaSouth);
        double xSouth = 0.0, zSouth = 0.0;
        double hSouth = heightFunc.evaluate(xSouth, ySouth, zSouth);
        double rSouth = radius + hSouth * heightScale;
        vertices.add(new double[] { rSouth * xSouth, rSouth * ySouth, rSouth * zSouth });
        texCoords.add(new double[] { 0.5, 1.0 });
        int southPoleIndex = vertCount++;

        for (int j = 0; j < lonSteps; j++) {
            int nextRowStart = rowStartIndices[1];
            faces.add(new int[] { northPoleIndex, nextRowStart + j, nextRowStart + j + 1 });
        }

        for (int i = 1; i < latSteps - 1; i++) {
            int rowStart = rowStartIndices[i];
            int nextRowStart = rowStartIndices[i + 1];
            for (int j = 0; j < lonSteps; j++) {
                int v0 = rowStart + j;
                int v1 = v0 + 1;
                int v2 = nextRowStart + j;
                int v3 = v2 + 1;
                faces.add(new int[] { v0, v1, v2 });
                faces.add(new int[] { v1, v3, v2 });
            }
        }

        int prevRowStart = rowStartIndices[latSteps - 1];
        for (int j = 0; j < lonSteps; j++) {
            faces.add(new int[] { southPoleIndex, prevRowStart + j + 1, prevRowStart + j });
        }

        try (BufferedWriter writer = Files.newBufferedWriter(objPath)) {
            writer.write("# Planet OBJ with optimized poles\n");
            writer.write("mtllib planet.mtl\n");

            for (double[] v : vertices) {
                writer.write(String.format("v %f %f %f%n", v[0], v[1], v[2]));
            }
            for (double[] vt : texCoords) {
                writer.write(String.format("vt %f %f%n", vt[0], vt[1]));
            }
            for (int[] f : faces) {
                writer.write(String.format("f %d/%d %d/%d %d/%d%n",
                        f[0] + 1, f[0] + 1,
                        f[1] + 1, f[1] + 1,
                        f[2] + 1, f[2] + 1));
            }
        }
    }
}