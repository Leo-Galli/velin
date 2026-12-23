package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.core.platform.BallRenderer;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.platform.legacy.adapter.VersionAdapter;
import io.github.leogalli.velin.platform.legacy.adapter.VersionAdapters;
import io.github.leogalli.velin.platform.legacy.capability.CapabilityProfile;
import io.github.leogalli.velin.platform.legacy.capability.MinecraftVersion;
import io.github.leogalli.velin.platform.legacy.render.ClientAwareBallRenderer;
import io.github.leogalli.velin.platform.legacy.render.PacketArmorStandBallRenderer;
import io.github.leogalli.velin.platform.paper.PaperBallRenderer;
import org.bukkit.plugin.Plugin;

/**
 * Selects the ball renderer from the detected server capability band and
 * whether {@code ItemDisplay} exists on this runtime.
 */
public final class BallRendererFactory {

    private BallRendererFactory() {
    }

    /**
     * Result of renderer selection.
     *
     * @param renderer live renderer
     * @param adapter selected version adapter
     * @param profile server capability profile
     */
    public record Selection(ClientAwareBallRenderer renderer, VersionAdapter adapter, CapabilityProfile profile) {
    }

    /**
     * Builds the renderer used by the training ball and later matches.
     *
     * @param plugin owning plugin
     * @param scheduler platform scheduler
     * @param serverVersion detected server version
     * @return selection
     */
    public static Selection create(Plugin plugin, PlatformScheduler scheduler, MinecraftVersion serverVersion) {
        VersionAdapter adapter = VersionAdapters.forServer(serverVersion);
        CapabilityProfile profile = adapter.profile();
        PacketArmorStandBallRenderer packets = new PacketArmorStandBallRenderer();
        BallRenderer primary;
        if (profile.itemDisplay() && displayEntitiesPresent()) {
            primary = new PaperBallRenderer(scheduler);
        } else {
            primary = packets;
        }
        ClientAwareBallRenderer renderer =
                new ClientAwareBallRenderer(plugin, scheduler, primary, packets, profile);
        return new Selection(renderer, adapter, profile);
    }

    /**
     * Pure selection used by unit tests: display path only when the band and
     * runtime both support {@code ItemDisplay}.
     *
     * @param profile server profile
     * @param displayEntitiesPresent whether ItemDisplay and Interaction classes exist
     * @return {@code true} when the Paper display renderer should be primary
     */
    public static boolean useDisplayRenderer(CapabilityProfile profile, boolean displayEntitiesPresent) {
        return profile.itemDisplay() && displayEntitiesPresent;
    }

    static boolean displayEntitiesPresent() {
        try {
            Class.forName("org.bukkit.entity.ItemDisplay");
            Class.forName("org.bukkit.entity.Interaction");
            return true;
        } catch (ClassNotFoundException exception) {
            return false;
        }
    }
}
