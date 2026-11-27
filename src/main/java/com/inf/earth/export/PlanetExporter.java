package com.inf.earth.export;

import com.inf.earth.math.HeightFunction;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class PlanetExporter {
    private final HeightFunction heightFunc;
    private final int lonSteps;
    private final int latSteps;
    private final double radius;
    private final double heightScale;

    public PlanetExporter(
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

    /**
     * 根据格式导出网格文件
     * 
     * @param path   输出路径（不含扩展名或含扩展名）
     * @param format "obj" 或 "ply"
     */
    public void export(Path path, String format) throws IOException {
        List<double[]> vertices = new ArrayList<>();
        List<double[]> texCoords = new ArrayList<>();
        List<int[]> faces = new ArrayList<>();
        generateMesh(vertices, texCoords, faces);

        switch (format.toLowerCase()) {
            case "ply":
                exportBinaryPly(path, vertices, texCoords, faces);
                break;
            case "obj":
            default:
                exportObj(path, vertices, texCoords, faces);
                break;
        }
    }

    // ================= 网格生成 =================
    private void generateMesh(List<double[]> vertices, List<double[]> texCoords, List<int[]> faces) {
        int vertCount = 0;

        // 北极点 (i = 0)
        double thetaNorth = 0.0;
        double yNorth = Math.cos(thetaNorth);
        double hNorth = heightFunc.evaluate(0.0, yNorth, 0.0);
        double rNorth = radius + hNorth * heightScale;
        vertices.add(new double[] { rNorth * 0.0, rNorth * yNorth, rNorth * 0.0 });
        texCoords.add(new double[] { 0.5, 0.0 });
        int northPoleIndex = vertCount++;

        // 记录每行起始索引，便于生成面
        int[] rowStartIndices = new int[latSteps + 1];
        rowStartIndices[0] = northPoleIndex;

        // 中间纬度带 (i = 1 ... latSteps - 1)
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

        // 南极点 (i = latSteps)
        rowStartIndices[latSteps] = vertCount;
        double thetaSouth = Math.PI;
        double ySouth = Math.cos(thetaSouth);
        double hSouth = heightFunc.evaluate(0.0, ySouth, 0.0);
        double rSouth = radius + hSouth * heightScale;
        vertices.add(new double[] { rSouth * 0.0, rSouth * ySouth, rSouth * 0.0 });
        texCoords.add(new double[] { 0.5, 1.0 });
        int southPoleIndex = vertCount++;

        // 生成面
        // 北极帽
        int nextRowStart = rowStartIndices[1];
        for (int j = 0; j < lonSteps; j++) {
            faces.add(new int[] { northPoleIndex, nextRowStart + j, nextRowStart + j + 1 });
        }

        // 中间行
        for (int i = 1; i < latSteps - 1; i++) {
            int rowStart = rowStartIndices[i];
            nextRowStart = rowStartIndices[i + 1];
            for (int j = 0; j < lonSteps; j++) {
                int v0 = rowStart + j;
                int v1 = v0 + 1;
                int v2 = nextRowStart + j;
                int v3 = v2 + 1;
                faces.add(new int[] { v0, v1, v2 });
                faces.add(new int[] { v1, v3, v2 });
            }
        }

        // 南极帽
        int prevRowStart = rowStartIndices[latSteps - 1];
        for (int j = 0; j < lonSteps; j++) {
            faces.add(new int[] { southPoleIndex, prevRowStart + j + 1, prevRowStart + j });
        }
    }

    // ================= PLY 二进制导出 =================
    private void exportBinaryPly(Path path, List<double[]> vertices, List<double[]> texCoords, List<int[]> faces)
            throws IOException {
        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)))) {
            // 头部
            dos.writeBytes("ply\n");
            dos.writeBytes("format binary_little_endian 1.0\n");
            dos.writeBytes("element vertex " + vertices.size() + "\n");
            dos.writeBytes("property float x\n");
            dos.writeBytes("property float y\n");
            dos.writeBytes("property float z\n");
            dos.writeBytes("property float s\n");
            dos.writeBytes("property float t\n");
            dos.writeBytes("element face " + faces.size() + "\n");
            dos.writeBytes("property list uchar int vertex_indices\n");
            dos.writeBytes("end_header\n");

            // 顶点数据
            for (int i = 0; i < vertices.size(); i++) {
                double[] v = vertices.get(i);
                double[] vt = texCoords.get(i);
                dos.writeFloat((float) v[0]);
                dos.writeFloat((float) v[1]);
                dos.writeFloat((float) v[2]);
                dos.writeFloat((float) vt[0]);
                dos.writeFloat((float) vt[1]);
            }

            // 面数据
            for (int[] f : faces) {
                dos.writeByte(3);
                dos.writeInt(f[0]); // PLY 索引从 0 开始
                dos.writeInt(f[1]);
                dos.writeInt(f[2]);
            }
        }
    }

    // ================= OBJ 文本导出 =================
    private void exportObj(Path path, List<double[]> vertices, List<double[]> texCoords, List<int[]> faces)
            throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path)) {
            writer.write("# Planet mesh\n");
            writer.write("mtllib planet.mtl\n");

            for (double[] v : vertices) {
                writer.write(String.format("v %.4f %.4f %.4f%n", v[0], v[1], v[2]));
            }
            for (double[] vt : texCoords) {
                writer.write(String.format("vt %.4f %.4f%n", vt[0], vt[1]));
            }
            for (int[] f : faces) {
                // OBJ 索引从 1 开始
                writer.write(String.format("f %d/%d %d/%d %d/%d%n",
                        f[0] + 1, f[0] + 1,
                        f[1] + 1, f[1] + 1,
                        f[2] + 1, f[2] + 1));
            }
        }
    }
}