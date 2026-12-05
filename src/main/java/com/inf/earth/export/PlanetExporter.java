package com.inf.earth.export;

import com.inf.earth.math.HeightFunction;

import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class PlanetExporter {
    private final HeightFunction heightFunc;
    private final int lonSteps;
    private final int latSteps;
    private final double radius;
    private final double heightScale;
    private final int vertexCount;
    private final int textureCount;
    private final int faceCount;

    public PlanetExporter(
            HeightFunction heightFunc,
            int lonSteps,
            int latSteps,
            double radius,
            double heightScale) {
        if (lonSteps < 3 || latSteps < 2) {
            throw new IllegalArgumentException("lonSteps must be at least 3 and latSteps must be at least 2");
        }
        long ringCount = latSteps - 1L;
        long vertices = ringCount * lonSteps + 2;
        long textures = ringCount * (lonSteps + 1L) + 2L * lonSteps;
        long faces = 2 * ringCount * lonSteps;
        if (textures > Integer.MAX_VALUE || faces > Integer.MAX_VALUE || 3L * lonSteps > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Mesh exceeds the supported index or face count");
        }
        this.heightFunc = heightFunc;
        this.lonSteps = lonSteps;
        this.latSteps = latSteps;
        this.radius = radius;
        this.heightScale = heightScale;
        this.vertexCount = (int) vertices;
        this.textureCount = (int) textures;
        this.faceCount = (int) faces;
    }

    /** Replaces the supplied path only after writing and validating the mesh. PLY splits positions at UV seams. */
    public void export(Path path, String format) throws IOException {
        if ("ply".equalsIgnoreCase(format)) {
            publish(path, Layout.PLY_VERTEX_UV);
        } else if ("obj".equalsIgnoreCase(format)) {
            publish(path, Layout.OBJ);
        } else {
            throw new IllegalArgumentException("Unsupported export format: " + format);
        }
    }

    /** Keeps PLY indices welded. Readers must use face texcoord to recover UVs at the seam and poles. */
    public void exportWeldedPly(Path path) throws IOException {
        publish(path, Layout.PLY_WELDED);
    }

    private void publish(Path path, Layout layout) throws IOException {
        Path target = path.toAbsolutePath();
        Path parent = target.getParent();
        if (parent == null || Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new FileSystemException(target.toString(), null, "Target is a directory");
        }
        Path temporary = Files.createTempFile(parent, ".earth-", ".tmp");
        try {
            if (layout == Layout.OBJ) {
                exportObj(temporary);
            } else {
                exportBinaryPly(temporary, layout);
            }
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException | Error failure) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException | RuntimeException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    private void writeVertices(Layout layout, VertexSink sink) throws IOException {
        double[] north = { 0.0, coordinate(sampleRadius(0.0, 1.0, 0.0), layout), 0.0 };
        writePole(sink, north[1], 0.0, layout);
        double[] previous = new double[3 * lonSteps];
        double[] ring = new double[3 * lonSteps];

        for (int i = 1; i < latSteps; i++) {
            double theta = Math.PI * i / latSteps;
            double sinTheta = Math.sin(theta);
            double y = Math.cos(theta);
            double v = (double) i / latSteps;
            for (int j = 0; j < lonSteps; j++) {
                double phi = 2 * Math.PI * j / lonSteps;
                double x = sinTheta * Math.cos(phi);
                double z = sinTheta * Math.sin(phi);
                double r = sampleRadius(x, y, z);
                int offset = 3 * j;
                ring[offset] = coordinate(r * x, layout);
                ring[offset + 1] = coordinate(r * y, layout);
                ring[offset + 2] = coordinate(r * z, layout);
                sink.write(ring[offset], ring[offset + 1], ring[offset + 2], longitudeU(j), v);
            }
            if (layout == Layout.PLY_VERTEX_UV) {
                sink.write(ring[0], ring[1], ring[2], 1.0, v);
            }
            for (int j = 0; j < lonSteps; j++) {
                int current = 3 * j;
                int next = 3 * ((j + 1) % lonSteps);
                if (i == 1) {
                    requireOutwardFace(layout, north, 0, ring, next, ring, current);
                } else {
                    requireOutwardFace(layout, previous, current, previous, next, ring, current);
                    requireOutwardFace(layout, previous, next, ring, next, ring, current);
                }
            }
            double[] swap = previous;
            previous = ring;
            ring = swap;
        }

        double[] south = { 0.0, coordinate(-sampleRadius(0.0, -1.0, 0.0), layout), 0.0 };
        for (int j = 0; j < lonSteps; j++) {
            requireOutwardFace(layout, south, 0, previous, 3 * j, previous, 3 * ((j + 1) % lonSteps));
        }
        writePole(sink, south[1], 1.0, layout);
    }

    private void writePole(VertexSink sink, double y, double v, Layout layout) throws IOException {
        if (layout == Layout.PLY_VERTEX_UV) {
            for (int j = 0; j < lonSteps; j++) {
                sink.write(0.0, y, 0.0, sectorU(j), v);
            }
        } else {
            sink.write(0.0, y, 0.0, 0.5, v);
        }
    }

    private double sampleRadius(double x, double y, double z) throws IOException {
        double r = Math.fma(heightFunc.evaluate(x, y, z), heightScale, radius);
        if (!Double.isFinite(r) || r <= 0.0) {
            throw new IOException("Expected a positive finite radius at direction " + x + ", " + y + ", " + z);
        }
        return r;
    }

    private static double coordinate(double value, Layout layout) throws IOException {
        if (layout == Layout.OBJ) {
            return value;
        }
        float narrowed = (float) value;
        if (!Float.isFinite(narrowed)) {
            throw new IOException("Coordinate outside the finite PLY float range: " + value);
        }
        return narrowed;
    }

    private static void requireOutwardFace(Layout layout, double[] a, int ai, double[] b, int bi, double[] c, int ci)
            throws IOException {
        int sign = radialOrientation(layout, a, ai, b, bi, c, ci);
        if (sign == 0) {
            throw new IOException("Vertex coordinates collapse a mesh triangle or place it in a plane through the origin");
        }
        if (sign < 0) {
            throw new IOException("Vertex coordinates turn a mesh triangle inward");
        }
    }

    private static int radialOrientation(Layout layout, double[] a, int ai, double[] b, int bi, double[] c, int ci) {
        // a dot (b cross c) gives the radial orientation without subtracting vertices of very different magnitudes.
        // Widened float coordinates are already within the safe exponent range.
        if (layout != Layout.OBJ || (safeTripleProducts(a, ai) && safeTripleProducts(b, bi)
                && safeTripleProducts(c, ci))) {
            double p = a[ai] * b[bi + 1] * c[ci + 2];
            double q = a[ai + 1] * b[bi + 2] * c[ci];
            double r = a[ai + 2] * b[bi] * c[ci + 1];
            double s = a[ai] * b[bi + 2] * c[ci + 1];
            double t = a[ai + 1] * b[bi] * c[ci + 2];
            double u = a[ai + 2] * b[bi + 1] * c[ci];
            double determinant = (p + q + r) - (s + t + u);
            double magnitude = Math.abs(p) + Math.abs(q) + Math.abs(r) + Math.abs(s) + Math.abs(t) + Math.abs(u);
            // Each term goes through at most five roundings. Leave margin for rounding in the bound itself.
            if (Math.abs(determinant) > 0x1p-48 * magnitude) {
                return determinant > 0.0 ? 1 : -1;
            }
        }
        return exactRadialOrientation(a, ai, b, bi, c, ci);
    }

    private static boolean safeTripleProducts(double[] vertex, int offset) {
        // Three factors in this range leave exponent headroom for the determinant and its error bound.
        for (int i = offset; i < offset + 3; i++) {
            double magnitude = Math.abs(vertex[i]);
            if (magnitude != 0.0 && (magnitude < 0x1p-300 || magnitude > 0x1p300)) {
                return false;
            }
        }
        return true;
    }

    private static int exactRadialOrientation(double[] a, int ai, double[] b, int bi, double[] c, int ci) {
        BigDecimal ax = new BigDecimal(a[ai]), ay = new BigDecimal(a[ai + 1]), az = new BigDecimal(a[ai + 2]);
        BigDecimal bx = new BigDecimal(b[bi]), by = new BigDecimal(b[bi + 1]), bz = new BigDecimal(b[bi + 2]);
        BigDecimal cx = new BigDecimal(c[ci]), cy = new BigDecimal(c[ci + 1]), cz = new BigDecimal(c[ci + 2]);
        return ax.multiply(by.multiply(cz).subtract(bz.multiply(cy)))
                .add(ay.multiply(bz.multiply(cx).subtract(bx.multiply(cz))))
                .add(az.multiply(bx.multiply(cy).subtract(by.multiply(cx))))
                .signum();
    }

    private int vertexRow(int latitude) {
        return 1 + (latitude - 1) * lonSteps;
    }

    private int textureRow(int latitude) {
        return lonSteps + (latitude - 1) * (lonSteps + 1);
    }

    private double longitudeU(int j) {
        return (double) j / lonSteps;
    }

    private double sectorU(int j) {
        return (j + 0.5) / lonSteps;
    }

    private void writeFaces(FaceSink sink) throws IOException {
        // Wrap position indices at the seam, but keep separate texture coordinates for U=0 and U=1.
        for (int j = 0; j < lonSteps; j++) {
            int next = (j + 1) % lonSteps;
            sink.write(0, vertexRow(1) + next, vertexRow(1) + j, j, textureRow(1) + j + 1, textureRow(1) + j);
        }

        for (int i = 1; i < latSteps - 1; i++) {
            int top = vertexRow(i);
            int bottom = vertexRow(i + 1);
            int topTexture = textureRow(i);
            int bottomTexture = textureRow(i + 1);
            for (int j = 0; j < lonSteps; j++) {
                int next = (j + 1) % lonSteps;
                sink.write(top + j, top + next, bottom + j,
                        topTexture + j, topTexture + j + 1, bottomTexture + j);
                sink.write(top + next, bottom + next, bottom + j,
                        topTexture + j + 1, bottomTexture + j + 1, bottomTexture + j);
            }
        }

        int lastRow = vertexRow(latSteps - 1);
        int lastTextureRow = textureRow(latSteps - 1);
        for (int j = 0; j < lonSteps; j++) {
            int next = (j + 1) % lonSteps;
            sink.write(vertexCount - 1, lastRow + j, lastRow + next,
                    textureCount - lonSteps + j, lastTextureRow + j, lastTextureRow + j + 1);
        }
    }

    private void exportBinaryPly(Path path, Layout layout) throws IOException {
        boolean vertexUvs = layout == Layout.PLY_VERTEX_UV;
        String header = "ply\n"
                + "format binary_little_endian 1.0\n"
                + "element vertex " + (vertexUvs ? textureCount : vertexCount) + "\n"
                + "property float x\nproperty float y\nproperty float z\n"
                + "property float s\nproperty float t\n"
                + "element face " + faceCount + "\n"
                + "property list uchar int vertex_indices\n"
                + "property list uchar float texcoord\n"
                + "end_header\n";
        ByteBuffer row = ByteBuffer.allocate(2 + 3 * Integer.BYTES + 6 * Float.BYTES)
                .order(ByteOrder.LITTLE_ENDIAN);
        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(path))) {
            out.write(header.getBytes(StandardCharsets.US_ASCII));
            writeVertices(layout, (x, y, z, u, v) -> {
                row.clear();
                row.putFloat((float) x).putFloat((float) y).putFloat((float) z)
                        .putFloat((float) u).putFloat((float) v);
                out.write(row.array(), 0, row.position());
            });
            writeFaces((a, b, c, ta, tb, tc) -> {
                row.clear();
                row.put((byte) 3).putInt(vertexUvs ? ta : a).putInt(vertexUvs ? tb : b)
                        .putInt(vertexUvs ? tc : c).put((byte) 6);
                putTexture(row, ta);
                putTexture(row, tb);
                putTexture(row, tc);
                out.write(row.array(), 0, row.position());
            });
        }
    }

    private void putTexture(ByteBuffer row, int textureIndex) {
        int southStart = textureCount - lonSteps;
        if (textureIndex < lonSteps) {
            row.putFloat((float) sectorU(textureIndex)).putFloat(0f);
        } else if (textureIndex >= southStart) {
            row.putFloat((float) sectorU(textureIndex - southStart)).putFloat(1f);
        } else {
            int ringIndex = textureIndex - lonSteps;
            row.putFloat((float) longitudeU(ringIndex % (lonSteps + 1)))
                    .putFloat((float) ((double) (ringIndex / (lonSteps + 1) + 1) / latSteps));
        }
    }

    private void exportObj(Path path) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path)) {
            writer.write("# Planet mesh\n");
            writeVertices(Layout.OBJ, (x, y, z, u, v) -> writer.write("v " + x + " " + y + " " + z + "\n"));
            writePoleUvs(writer, 0.0);
            for (int i = 1; i < latSteps; i++) {
                double v = (double) i / latSteps;
                for (int j = 0; j <= lonSteps; j++) {
                    writer.write("vt " + longitudeU(j) + " " + v + "\n");
                }
            }
            writePoleUvs(writer, 1.0);
            writeFaces((a, b, c, ta, tb, tc) -> writer.write(
                    "f " + (a + 1) + "/" + (ta + 1) + " " + (b + 1) + "/" + (tb + 1)
                            + " " + (c + 1) + "/" + (tc + 1) + "\n"));
        }
    }

    private void writePoleUvs(BufferedWriter writer, double v) throws IOException {
        for (int j = 0; j < lonSteps; j++) {
            writer.write("vt " + sectorU(j) + " " + v + "\n");
        }
    }

    private enum Layout {
        OBJ, PLY_VERTEX_UV, PLY_WELDED
    }

    @FunctionalInterface
    private interface VertexSink {
        void write(double x, double y, double z, double u, double v) throws IOException;
    }

    @FunctionalInterface
    private interface FaceSink {
        void write(int a, int b, int c, int ta, int tb, int tc) throws IOException;
    }
}
