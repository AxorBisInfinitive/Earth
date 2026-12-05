package com.inf.earth.export;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.inf.earth.config.EarthConfig;
import com.inf.earth.config.ExportConfig;
import com.inf.earth.math.HeightFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanetExporterTest {
    private static final HeightFunction FLAT = (x, y, z) -> 0.0;

    @TempDir
    Path directory;

    @Test
    void plyVertexUvsMatchFaceUvsAcrossTheSeamAndBothPoles() throws IOException {
        Path path = directory.resolve("earth.ply");
        new PlanetExporter(FLAT, 8, 3, 1.0, 0.01).export(path, ExportFormat.PLY);
        PlyData ply = readPly(path, 34, 32);

        assertArrayEquals(new double[] { 0, 1, 0 }, ply.vertices().getFirst());
        assertArrayEquals(new int[] { 0, 9, 8 }, ply.faces().getFirst());
        assertArrayEquals(new int[] { 7, 16, 15 }, ply.faces().get(7));
        assertArrayEquals(ply.vertices().get(8), ply.vertices().get(16));
        assertArrayEquals(ply.vertices().get(17), ply.vertices().get(25));
        for (int i = 0; i < ply.faces().size(); i++) {
            int[] face = ply.faces().get(i);
            assertTrue(signedNormal(ply.vertices().get(face[0]), ply.vertices().get(face[1]),
                    ply.vertices().get(face[2])) > 0.0);
            for (int corner = 0; corner < face.length; corner++) {
                float[] uv = ply.vertexUvs().get(face[corner]);
                assertEquals(ply.faceUvs().get(i)[2 * corner], uv[0]);
                assertEquals(ply.faceUvs().get(i)[2 * corner + 1], uv[1]);
            }
        }
        assertPlySectorUvs(ply, 8);
    }

    @Test
    void weldedPlyHasClosedIndicesAndSectorUvsOnFaceCorners() throws IOException {
        Path path = directory.resolve("welded.ply");
        new PlanetExporter(FLAT, 8, 3, 1.0, 0.01).exportWeldedPly(path);
        PlyData ply = readPly(path, 18, 32);

        assertArrayEquals(new int[] { 0, 2, 1 }, ply.faces().getFirst());
        assertArrayEquals(new int[] { 0, 1, 8 }, ply.faces().get(7));
        assertClosedOutwardSphere(ply.vertices(), ply.faces());
        assertPlySectorUvs(ply, 8);
    }

    private static PlyData readPly(Path path, int vertexCount, int faceCount) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        String headerEnd = "end_header\n";
        int marker = new String(bytes, StandardCharsets.ISO_8859_1).indexOf(headerEnd);
        assertTrue(marker >= 0);
        int bodyStart = marker + headerEnd.length();
        String header = new String(bytes, 0, bodyStart, StandardCharsets.US_ASCII);
        assertTrue(header.startsWith("ply\nformat binary_little_endian 1.0\n"));
        assertTrue(header.contains("element vertex " + vertexCount + "\n"));
        assertTrue(header.contains("element face " + faceCount + "\n"));
        assertTrue(header.contains("property list uchar float texcoord\n"));

        ByteBuffer data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).position(bodyStart);
        List<double[]> vertices = new ArrayList<>();
        List<float[]> vertexUvs = new ArrayList<>();
        List<int[]> faces = new ArrayList<>();
        List<float[]> faceUvs = new ArrayList<>();
        for (int i = 0; i < vertexCount; i++) {
            vertices.add(new double[] { data.getFloat(), data.getFloat(), data.getFloat() });
            vertexUvs.add(new float[] { data.getFloat(), data.getFloat() });
        }
        for (int i = 0; i < faceCount; i++) {
            assertEquals(3, data.get());
            faces.add(new int[] { data.getInt(), data.getInt(), data.getInt() });
            assertEquals(6, data.get());
            float[] uv = new float[6];
            for (int j = 0; j < uv.length; j++) {
                uv[j] = data.getFloat();
            }
            faceUvs.add(uv);
        }
        assertFalse(data.hasRemaining());
        return new PlyData(vertices, vertexUvs, faces, faceUvs);
    }

    private static void assertPlySectorUvs(PlyData ply, int steps) {
        for (int j = 0; j < steps; j++) {
            float left = (float) j / steps;
            float right = (float) (j + 1) / steps;
            float middle = (left + right) / 2;
            assertArrayEquals(new float[] { middle, 0, right, 1f / 3, left, 1f / 3 }, ply.faceUvs().get(j));
            assertArrayEquals(new float[] { middle, 1, left, 2f / 3, right, 2f / 3 },
                    ply.faceUvs().get(ply.faces().size() - steps + j));
            for (int i = steps + 2 * j; i < steps + 2 * j + 2; i++) {
                float[] uv = ply.faceUvs().get(i);
                for (int corner = 0; corner < 3; corner++) {
                    assertTrue(uv[2 * corner] >= left && uv[2 * corner] <= right);
                }
            }
        }
    }

    @Test
    void bothObjExportersPreserveSeamUvsWithoutDuplicatingPositions() throws IOException {
        Path standard = directory.resolve("earth.obj");
        Path legacy = directory.resolve("legacy.obj");
        Locale original = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.GERMANY);
            new PlanetExporter(FLAT, 4, 3, 1.0, 0.01).export(standard, ExportFormat.OBJ);
            new PlanetObjExporter(FLAT, 4, 3, 1.0, 0.01).export(legacy);
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, original);
        }

        List<String> lines = Files.readAllLines(standard);
        assertEquals(lines, Files.readAllLines(legacy));
        assertTrue(lines.stream().noneMatch(line -> line.startsWith("mtllib ")));
        List<double[]> vertices = lines.stream().filter(line -> line.startsWith("v "))
                .map(PlanetExporterTest::parseCoordinates).toList();
        List<double[]> uvs = lines.stream().filter(line -> line.startsWith("vt "))
                .map(PlanetExporterTest::parseCoordinates).toList();
        List<int[][]> faces = lines.stream().filter(line -> line.startsWith("f "))
                .map(PlanetExporterTest::parseObjFace).toList();

        assertEquals(10, vertices.size());
        assertEquals(18, uvs.size());
        assertEquals(16, faces.size());
        assertArrayEquals(new double[] { 0, 1, 0 }, vertices.getFirst());
        int[][] firstFace = faces.getFirst();
        int[][] seamFace = faces.get(3);
        assertEquals(firstFace[2][0], seamFace[1][0]);
        assertArrayEquals(new double[] { 0.0, 1.0 / 3 }, uvs.get(firstFace[2][1]));
        assertArrayEquals(new double[] { 1.0, 1.0 / 3 }, uvs.get(seamFace[1][1]));
        for (int j = 0; j < 4; j++) {
            int[][] north = faces.get(j);
            int[][] south = faces.get(12 + j);
            double u = (j + 0.5) / 4;
            assertEquals(0, north[0][0]);
            assertEquals(vertices.size() - 1, south[0][0]);
            assertArrayEquals(new double[] { u, 0.0 }, uvs.get(north[0][1]));
            assertArrayEquals(new double[] { u, 1.0 }, uvs.get(south[0][1]));
        }
        assertClosedOutwardSphere(vertices, faces.stream()
                .map(face -> Arrays.stream(face).mapToInt(corner -> corner[0]).toArray()).toList());
    }

    @Test
    void objDoesNotRoundNearbyPolarVerticesTogether() throws IOException {
        Path path = directory.resolve("precise.obj");
        new PlanetExporter(FLAT, 512, 512, 1.0, 0.01).export(path, ExportFormat.OBJ);

        try (var lines = Files.lines(path)) {
            List<String> vertices = lines.filter(line -> line.startsWith("v ")).limit(5).toList();
            assertEquals(5, vertices.size());
            assertNotEquals(vertices.get(3), vertices.get(4));
            double[] a = parseCoordinates(vertices.get(3));
            double[] b = parseCoordinates(vertices.get(4));
            assertTrue(signedNormal(parseCoordinates(vertices.getFirst()), b, a) > 0.0);
        }
    }

    @Test
    void minimumResolutionStillMakesAClosedSphere() throws IOException {
        Path path = directory.resolve("minimum.obj");
        new PlanetExporter(FLAT, 3, 2, 1.0, 0.01).export(path, ExportFormat.OBJ);
        assertOutwardObj(path, 5, 6);
    }

    @Test
    void invalidResolutionsAreRejectedBeforeExport() {
        for (int[] steps : new int[][] { { 4, 1 }, { 0, 3 }, { 2, 3 }, { Integer.MAX_VALUE, 3 } }) {
            assertThrows(IllegalArgumentException.class,
                    () -> new PlanetExporter(FLAT, steps[0], steps[1], 1.0, 0.01));
            assertThrows(IllegalArgumentException.class,
                    () -> new PlanetObjExporter(FLAT, steps[0], steps[1], 1.0, 0.01));
        }
        EarthConfig zero = EarthConfig.builder().exportConfig(ExportConfig.zero()).build();
        assertThrows(IllegalArgumentException.class, zero::generate);
    }

    @Test
    void missingFormatDoesNotSampleTerrainOrCreateAnOutputFile() {
        Path path = directory.resolve("earth.obj");
        PlanetExporter exporter = new PlanetExporter((x, y, z) -> {
            throw new AssertionError("Missing format must be rejected before terrain is sampled");
        }, 4, 3, 1.0, 0.01);

        assertThrows(IllegalArgumentException.class, () -> exporter.export(path, null));
        assertThrows(IllegalArgumentException.class, () -> ExportConfig.builder().format(null).build());
        assertFalse(Files.exists(path));
    }

    @Test
    void failedSamplingDoesNotPublishOrReplaceAFileAndSuccessfulExportReplacesIt() throws IOException {
        for (ExportFormat format : ExportFormat.values()) {
            Path path = directory.resolve("target." + format.extension());
            PlanetExporter broken = new PlanetExporter((x, y, z) -> {
                if (y != 1.0) {
                    throw new IllegalStateException("Sampling failed");
                }
                return 0.0;
            }, 4, 3, 1.0, 0.01);
            assertThrows(IllegalStateException.class, () -> broken.export(path, format));
            assertFalse(Files.exists(path));
            assertDirectoryEntries();

            new PlanetExporter(FLAT, 4, 3, 1.0, 0.01).export(path, format);
            byte[] previous = Files.readAllBytes(path);
            assertThrows(IllegalStateException.class, () -> broken.export(path, format));
            assertArrayEquals(previous, Files.readAllBytes(path));
            assertDirectoryEntries(path);

            new PlanetExporter(FLAT, 4, 3, 2.0, 0.01).export(path, format);
            assertFalse(Arrays.equals(previous, Files.readAllBytes(path)));
            assertDirectoryEntries(path);
            Files.delete(path);
        }
    }

    @Test
    void positiveSampledRadiusSurvivesCancellationInEveryFormat() throws IOException {
        double eps = 0x1p-52;
        double[] north = { 0.0, 0x1p-104, 0.0 };
        PlanetExporter exporter = new PlanetExporter((x, y, z) -> -(1.0 - eps), 4, 3, 1.0, 1.0 + eps);
        Path obj = directory.resolve("tiny.obj");
        Path split = directory.resolve("tiny.ply");
        Path welded = directory.resolve("welded.ply");

        exporter.export(obj, ExportFormat.OBJ);
        exporter.export(split, ExportFormat.PLY);
        exporter.exportWeldedPly(welded);

        assertArrayEquals(north, parseCoordinates(Files.readAllLines(obj).get(1)));
        assertArrayEquals(north, readPly(split, 18, 16).vertices().getFirst());
        assertArrayEquals(north, readPly(welded, 10, 16).vertices().getFirst());
    }

    @Test
    void invalidSampledRadiiCannotReplaceAnExistingMesh() throws IOException {
        for (ExportFormat format : ExportFormat.values()) {
            Path path = directory.resolve("target." + format.extension());
            new PlanetExporter(FLAT, 4, 3, 1.0, 0.01).export(path, format);
            byte[] previous = Files.readAllBytes(path);
            for (double height : new double[] { -0.5, -1.0, Double.NaN, Double.POSITIVE_INFINITY }) {
                PlanetExporter exporter = new PlanetExporter((x, y, z) -> y == 1.0 ? 0.0 : height,
                        4, 3, 1.0, 2.0);
                IOException failure = assertThrows(IOException.class, () -> exporter.export(path, format));
                assertTrue(failure.getMessage().contains("positive finite radius"));
                assertArrayEquals(previous, Files.readAllBytes(path));
                assertDirectoryEntries(path);
            }
            Files.delete(path);
        }
    }

    @Test
    void plyRejectsOverflowAndFacesThatCollapseAtFloatPrecision() throws IOException {
        Path path = directory.resolve("invalid.ply");
        PlanetExporter overflow = new PlanetExporter(FLAT, 4, 3, 1e39, 0.0);
        IOException outOfRange = assertThrows(IOException.class, () -> overflow.export(path, ExportFormat.PLY));
        assertTrue(outOfRange.getMessage().contains("PLY float range"));
        for (double tinyRadius : new double[] { 1e-46, Float.MIN_VALUE }) {
            PlanetExporter underflow = new PlanetExporter(FLAT, 8, 8, tinyRadius, 0.0);
            IOException collapse = assertThrows(IOException.class, () -> underflow.export(path, ExportFormat.PLY));
            assertTrue(collapse.getMessage().contains("collapse"));
            assertThrows(IOException.class, () -> underflow.exportWeldedPly(path));
        }
        assertDirectoryEntries();
        for (double radius : new double[] { 1e-200, 1e200 }) {
            new PlanetExporter(FLAT, 4, 3, radius, 0.0).export(path, ExportFormat.OBJ);
            assertArrayEquals(new double[] { 0, radius, 0 }, parseCoordinates(Files.readAllLines(path).get(1)));
        }
    }

    @Test
    void validTrianglesWithVeryDifferentRadiiAreExported() throws IOException {
        HeightFunction spike = (x, y, z) -> x > 0.4 && x < 0.6 && y > 0.6 && y < 0.8 && z > 0.4 && z < 0.6
                ? 1e20 : 0.0;
        PlanetExporter exporter = new PlanetExporter(spike, 8, 4, 1.0, 1.0);
        Path obj = directory.resolve("spike.obj");
        exporter.export(obj, ExportFormat.OBJ);
        assertOutwardObj(obj, 26, 48);

        Path ply = directory.resolve("spike.ply");
        exporter.export(ply, ExportFormat.PLY);
        PlyData split = readPly(ply, 43, 48);
        assertOutwardFaces(split.vertices(), split.faces());

        exporter.exportWeldedPly(ply);
        PlyData welded = readPly(ply, 26, 48);
        assertClosedOutwardSphere(welded.vertices(), welded.faces());
    }

    @Test
    void plyRejectsFoldedFacesWithoutReplacingAnExistingMesh() throws IOException {
        double unit = Float.MIN_VALUE;
        HeightFunction lowSpot = (x, y, z) -> x < 0.0 && y > 0.8 && z < -0.5 ? -3 * unit : 0.0;
        PlanetExporter exporter = new PlanetExporter(lowSpot, 3, 5, 4 * unit, 1.0);
        Path obj = directory.resolve("unfolded.obj");
        exporter.export(obj, ExportFormat.OBJ);
        assertOutwardObj(obj, 14, 24);
        Files.delete(obj);

        Path ply = directory.resolve("existing.ply");
        new PlanetExporter(FLAT, 4, 2, unit, 0.0).export(ply, ExportFormat.PLY);
        byte[] previous = Files.readAllBytes(ply);

        IOException splitFailure = assertThrows(IOException.class, () -> exporter.export(ply, ExportFormat.PLY));
        assertTrue(splitFailure.getMessage().contains("inward"));
        assertArrayEquals(previous, Files.readAllBytes(ply));
        assertDirectoryEntries(ply);
        IOException weldedFailure = assertThrows(IOException.class, () -> exporter.exportWeldedPly(ply));
        assertTrue(weldedFailure.getMessage().contains("inward"));
        assertArrayEquals(previous, Files.readAllBytes(ply));
        assertDirectoryEntries(ply);
    }

    private static void assertOutwardObj(Path path, int vertexCount, int faceCount) throws IOException {
        List<String> lines = Files.readAllLines(path);
        List<double[]> vertices = lines.stream().filter(line -> line.startsWith("v "))
                .map(PlanetExporterTest::parseCoordinates).toList();
        List<int[]> faces = lines.stream().filter(line -> line.startsWith("f "))
                .map(PlanetExporterTest::parseObjFace)
                .map(face -> Arrays.stream(face).mapToInt(corner -> corner[0]).toArray()).toList();
        assertEquals(vertexCount, vertices.size());
        assertEquals(faceCount, faces.size());
        assertClosedOutwardSphere(vertices, faces);
    }

    private void assertDirectoryEntries(Path... expected) throws IOException {
        try (var files = Files.list(directory)) {
            assertEquals(List.of(expected), files.toList());
        }
    }

    private record PlyData(List<double[]> vertices, List<float[]> vertexUvs, List<int[]> faces, List<float[]> faceUvs) {
    }

    private static double[] parseCoordinates(String line) {
        return Arrays.stream(line.split(" ")).skip(1).mapToDouble(Double::parseDouble).toArray();
    }

    private static int[][] parseObjFace(String line) {
        return Arrays.stream(line.split(" ")).skip(1)
                .map(corner -> Arrays.stream(corner.split("/")).mapToInt(i -> Integer.parseInt(i) - 1).toArray())
                .toArray(int[][]::new);
    }

    private static void assertClosedOutwardSphere(List<double[]> vertices, List<int[]> faces) {
        assertOutwardFaces(vertices, faces);
        Map<Long, Integer> edges = new HashMap<>();
        for (int[] face : faces) {
            for (int i = 0; i < 3; i++) {
                int a = face[i];
                int b = face[(i + 1) % 3];
                long edge = ((long) Math.min(a, b) << 32) | Math.max(a, b);
                edges.merge(edge, 1, Integer::sum);
            }
        }
        assertTrue(edges.values().stream().allMatch(count -> count == 2), "Expected a closed mesh");
    }

    private static void assertOutwardFaces(List<double[]> vertices, List<int[]> faces) {
        for (int[] face : faces) {
            assertTrue(signedNormal(vertices.get(face[0]), vertices.get(face[1]), vertices.get(face[2])) > 0.0,
                    () -> "Expected outward face: " + Arrays.toString(face));
        }
    }

    private static double signedNormal(double[] a, double[] b, double[] c) {
        return a[0] * (b[1] * c[2] - b[2] * c[1])
                + a[1] * (b[2] * c[0] - b[0] * c[2])
                + a[2] * (b[0] * c[1] - b[1] * c[0]);
    }
}
