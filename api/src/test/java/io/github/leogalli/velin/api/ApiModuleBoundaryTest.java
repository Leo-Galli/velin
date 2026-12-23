package io.github.leogalli.velin.api;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ApiModuleBoundaryTest {

    @Test
    void apiBuildDoesNotDependOnImplementationModules() throws Exception {
        String gradle = Files.readString(Path.of("build.gradle.kts"));
        assertFalse(gradle.contains("project(\":core\")"));
        assertFalse(gradle.contains("project(\":physics\")"));
        assertFalse(gradle.contains("project(\":platform-paper\")"));
        assertFalse(gradle.contains("project(\":platform-legacy\")"));
        assertFalse(gradle.contains("project(\":plugin-dist\")"));
        assertTrue(gradle.contains("paper-api") || gradle.contains("libs.paper.api"));
    }

    @Test
    void publicTypesLiveUnderApiPackage() {
        assertTrue(VelinApi.class.getName().startsWith("io.github.leogalli.velin.api"));
        assertTrue(io.github.leogalli.velin.api.event.MatchStartEvent.class
                .getName()
                .startsWith("io.github.leogalli.velin.api"));
    }
}
