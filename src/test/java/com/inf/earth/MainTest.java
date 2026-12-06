package com.inf.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import com.inf.earth.config.EarthConfig;
import com.inf.earth.config.ExportConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {
    @TempDir
    Path directory;

    @Test
    void failedCliExportExitsNonzero() throws Exception {
        Path blockedPath = Files.createDirectory(directory.resolve("model output"));

        JavaResult result = runJava(Main.class, "-Dseed=-42", "-Dformat=PlY", "-Doutput=" + blockedPath);

        assertNotEquals(0, result.exitCode(), result.output());
        assertTrue(result.output().contains("IOException") || result.output().contains("FileSystemException")
                || result.output().contains("AccessDeniedException"), result.output());
        assertTrue(result.output().contains("Seed: -42"), result.output());
        String fileLog = Files.readString(directory.resolve("logs/latest.log"));
        assertTrue(fileLog.contains("Seed: -42"), fileLog);
        assertTrue(result.output().contains("format:          ply"), result.output());
        assertTrue(result.output().contains(blockedPath + ": Target is a directory"), result.output());
        assertTrue(Files.isDirectory(blockedPath));
    }

    @Test
    void cliRequiresAnOutputPath() throws Exception {
        for (List<String> options : List.of(List.<String>of(), List.of("-Doutput= "))) {
            JavaResult result = runJava(Main.class, options.toArray(String[]::new));

            assertNotEquals(0, result.exitCode(), result.output());
            assertTrue(result.output().contains("-Doutput=<path>"), result.output());
        }
    }

    @Test
    void cliDefaultsToObjAndCurrentTimeSeed() throws Exception {
        Files.createDirectory(directory.resolve("blocked"));
        long before = System.currentTimeMillis();
        JavaResult result = runJava(Main.class, "-Doutput=blocked");
        long after = System.currentTimeMillis();

        assertNotEquals(0, result.exitCode(), result.output());
        assertTrue(result.output().contains("format:          obj"), result.output());
        assertTrue(result.output().contains("blocked: Target is a directory"), result.output());
        var seedLine = Pattern.compile("Seed: (\\d+)").matcher(result.output());
        assertTrue(seedLine.find(), result.output());
        long seed = Long.parseLong(seedLine.group(1));
        assertTrue(seed >= before && seed <= after, result.output());
    }

    @Test
    void cliRejectsInvalidSeedAndFormat() throws Exception {
        for (String option : List.of("-Dseed=invalid", "-Dformat=stl")) {
            JavaResult result = runJava(Main.class, "-Doutput=unused", option);

            assertNotEquals(0, result.exitCode(), result.output());
            assertTrue(result.output().contains(option.split("=", 2)[0] + " must be"), result.output());
            assertFalse(Files.exists(directory.resolve("unused")));
        }
    }

    @Test
    void explicitExportPathIsUsedWithoutAppendingExtension() throws IOException {
        Path path = directory.resolve("small model");
        EarthConfig.supercontinent50c50(0)
                .exportConfig(ExportConfig.builder().lonSteps(4).latSteps(3).build())
                .build()
                .generate(path);

        assertTrue(Files.readAllLines(path).getFirst().startsWith("# Planet mesh"));
        assertFalse(Files.exists(directory.resolve("small model.obj")));
    }

    @Test
    void presetExportsWithOneObjExtension() throws Exception {
        JavaResult result = runJava(Preset.class);

        assertEquals(0, result.exitCode(), result.output());
        assertTrue(Files.isRegularFile(directory.resolve("earth.obj")));
        assertFalse(Files.exists(directory.resolve("earth.obj.obj")));
    }

    private JavaResult runJava(Class<?> mainClass, String... jvmArgs) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        Path log = directory.resolve("process.log");
        List<String> command = new ArrayList<>(List.of(java));
        command.addAll(List.of(jvmArgs));
        command.addAll(List.of("-cp", classpath, mainClass.getName()));
        Process process = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "JVM did not exit");
            return new JavaResult(process.exitValue(), Files.readString(log));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly().waitFor();
            }
        }
    }

    private record JavaResult(int exitCode, String output) {
    }

    public static class Preset {
        public static void main(String[] args) throws IOException {
            EarthConfig.supercontinent50c50(0).build().generate();
        }
    }
}
