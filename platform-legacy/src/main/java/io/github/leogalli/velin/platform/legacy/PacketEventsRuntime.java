package io.github.leogalli.velin.platform.legacy;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import java.util.Objects;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Bundled PacketEvents lifecycle. Load during plugin load, inject on enable,
 * and uninject on disable so Netty handlers do not leak across reloads.
 */
public final class PacketEventsRuntime {

    private PacketEventsRuntime() {
    }

    /**
     * Builds and loads the relocated PacketEvents instance.
     *
     * <p>Must run from {@link JavaPlugin#onLoad()} so the injector is ready
     * before other plugins finish enabling. Update checks are disabled because
     * Velin ships a pinned PacketEvents build.
     *
     * @param plugin owning plugin
     */
    public static void load(JavaPlugin plugin) {
        Objects.requireNonNull(plugin, "plugin");
        PacketEventsAPI<Plugin> api = SpigotPacketEventsBuilder.build(plugin);
        PacketEvents.setAPI(api);
        api.getSettings().checkForUpdates(false).reEncodeByDefault(false);
        api.load();
    }

    /**
     * Injects PacketEvents into the server channel pipeline.
     *
     * @param plugin owning plugin
     */
    public static void init(JavaPlugin plugin) {
        Objects.requireNonNull(plugin, "plugin");
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (api == null || !api.isLoaded()) {
            throw new IllegalStateException("PacketEvents was not loaded");
        }
        api.init();
        if (!api.isInitialized() || api.isTerminated()) {
            throw new IllegalStateException("PacketEvents failed to initialize");
        }
    }

    /**
     * Uninjects PacketEvents. Safe to call when load never completed.
     */
    public static void terminate() {
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (api == null) {
            return;
        }
        if (!api.isTerminated()) {
            api.terminate();
        }
    }

    /**
     * Returns whether PacketEvents is loaded, initialized, and not terminated.
     *
     * @return {@code true} when packet APIs may be used
     */
    public static boolean active() {
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        return api != null && api.isLoaded() && api.isInitialized() && !api.isTerminated();
    }

    /**
     * Status text for {@code /velin version}.
     *
     * @return bundled PacketEvents status
     */
    public static String statusLine() {
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        if (api == null) {
            return "bundled, not loaded";
        }
        if (api.isTerminated()) {
            return "bundled, terminated";
        }
        if (api.isInitialized()) {
            return "bundled, initialized";
        }
        if (api.isLoaded()) {
            return "bundled, loaded";
        }
        return "bundled, inactive";
    }
}
