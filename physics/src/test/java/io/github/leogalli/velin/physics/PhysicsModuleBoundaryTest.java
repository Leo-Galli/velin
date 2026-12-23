package io.github.leogalli.velin.physics;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class PhysicsModuleBoundaryTest {

    @Test
    void physicsBuildHasNoMinecraftOrSiblingRuntimeDependency() throws Exception {
        String gradle = Files.readString(Path.of("build.gradle.kts"));
        assertFalse(gradle.contains("paper-api"));
        assertFalse(gradle.contains("bukkit"));
        assertFalse(gradle.contains("project(\":api\")"));
        assertFalse(gradle.contains("project(\":core\")"));
        assertFalse(gradle.contains("project(\":platform-paper\")"));
        assertFalse(gradle.contains("project(\":platform-legacy\")"));
    }

    @Test
    void sourcesDoNotImportMinecraftTypes() throws IOException {
        Path root = Path.of("src/main/java");
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(path -> path.toString().endsWith(".java")).forEach(this::assertNoMinecraftImport);
        }
        assertTrue(BallIntegrator.class.getName().startsWith("io.github.leogalli.velin.physics"));
    }

    private void assertNoMinecraftImport(Path path) {
        try {
            String source = Files.readString(path).toLowerCase(Locale.ROOT);
            assertFalse(source.contains("org.bukkit"), path.toString());
            assertFalse(source.contains("io.papermc"), path.toString());
            assertFalse(source.contains("net.minecraft"), path.toString());
            assertFalse(source.contains("org.spigotmc"), path.toString());
        } catch (IOException exception) {
            throw new IllegalStateException(path.toString(), exception);
        }
    }
}
