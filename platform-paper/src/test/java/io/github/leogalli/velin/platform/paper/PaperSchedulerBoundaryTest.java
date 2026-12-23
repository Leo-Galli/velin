package io.github.leogalli.velin.platform.paper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PaperSchedulerBoundaryTest {

    @Test
    void paperSchedulerNeverUsesLegacyBukkitScheduler() throws Exception {
        String source = Files.readString(Path.of(
                "src/main/java/io/github/leogalli/velin/platform/paper/PaperPlatformScheduler.java"));
        assertFalse(source.contains("Bukkit.getScheduler()"));
        assertFalse(source.contains("getServer().getScheduler()"));
        assertFalse(source.contains("org.bukkit.scheduler"));
        assertTrue(source.contains("getGlobalRegionScheduler()"));
        assertTrue(source.contains("getRegionScheduler()"));
        assertTrue(source.contains("getAsyncScheduler()"));
        assertTrue(source.contains("entity.getScheduler()") || source.contains("target.getScheduler()"));
    }
}
