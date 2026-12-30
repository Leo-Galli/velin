package io.github.leogalli.velin.plugin;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PluginMetadataTest {

    @Test
    void pluginDescriptorsDeclareFoliaAndMainClass() throws Exception {
        String pluginYml = Files.readString(Path.of("src/main/resources/plugin.yml"));
        String paperYml = Files.readString(Path.of("src/main/resources/paper-plugin.yml"));
        assertTrue(pluginYml.contains("folia-supported: true"));
        assertTrue(paperYml.contains("folia-supported: true"));
        assertTrue(pluginYml.contains("main: io.github.leogalli.velin.plugin.VelinPlugin"));
        assertTrue(paperYml.contains("main: io.github.leogalli.velin.plugin.VelinPlugin"));
        assertTrue(pluginYml.contains("velin:"));
        assertTrue(pluginYml.contains("velin.admin.setup"));
        assertTrue(paperYml.contains("velin.admin.setup"));
        assertTrue(pluginYml.contains("ProtocolLib"));
        assertTrue(pluginYml.contains("ProtocolSupport"));
        assertTrue(pluginYml.contains("ViaVersion"));
        assertTrue(pluginYml.contains("ViaBackwards"));
        assertTrue(pluginYml.contains("ViaRewind"));
        assertTrue(pluginYml.contains("Geyser-Spigot"));
        assertTrue(paperYml.contains("ProtocolLib"));
        assertTrue(paperYml.contains("ViaVersion"));
        assertTrue(paperYml.contains("Geyser-Spigot"));
    }
}
