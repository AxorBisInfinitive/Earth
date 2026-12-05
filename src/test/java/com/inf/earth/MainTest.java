package com.inf.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import com.inf.earth.config.EarthConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {
    @TempDir
    Path directory;

    @Test
    void failedCliExportExitsNonzero() throws Exception {
        Path blockedPath = Files.createDirectory(directory.resolve("earth.ply"));

        JavaResult result = runJava(Main.class);

        assertNotEquals(0, result.exitCode(), result.output());
        assertTrue(result.output().contains("IOException") || result.output().contains("FileSystemException")
                || result.output().contains("AccessDeniedException"), result.output());
        assertTrue(result.output().contains("earth.ply"), result.output());
        assertTrue(Files.isDirectory(blockedPath));
    }

    @Test
    void presetExportsWithOneObjExtension() throws Exception {
        JavaResult result = runJava(Preset.class);

        assertEquals(0, result.exitCode(), result.output());
        assertTrue(Files.isRegularFile(directory.resolve("earth.obj")));
        assertFalse(Files.exists(directory.resolve("earth.obj.obj")));
    }

    private JavaResult runJava(Class<?> mainClass) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        Path log = directory.resolve("process.log");
        Process process = new ProcessBuilder(java, "-cp", classpath, mainClass.getName())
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
