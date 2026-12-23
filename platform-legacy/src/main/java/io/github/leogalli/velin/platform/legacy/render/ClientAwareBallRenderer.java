package io.github.leogalli.velin.platform.legacy.render;

import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.core.platform.BallDisplay;
import io.github.leogalli.velin.core.platform.BallRenderer;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.platform.legacy.capability.CapabilityProfile;
import io.github.leogalli.velin.platform.legacy.capability.ClientVersionProbe;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/**
 * Renders the server-band visual, then degrades per viewer when PacketEvents
 * reports a client that cannot see {@code ItemDisplay}.
 *
 * <p>Legacy clients have the server display entities hidden and receive the
 * armor-stand packet pair instead. Match rules stay unchanged.
 */
public final class ClientAwareBallRenderer implements BallRenderer, Listener {

    private final Plugin plugin;
    private final PlatformScheduler scheduler;
    private final BallRenderer primary;
    private final PacketArmorStandBallRenderer packets;
    private final CapabilityProfile serverProfile;
    private final boolean primaryIsPacket;
    private final Map<UUID, BallDisplay> displays = new ConcurrentHashMap<>();

    /**
     * Creates a viewer-aware renderer.
     *
     * @param plugin owning plugin, used by {@link Player#hideEntity}
     * @param scheduler platform scheduler used to hide entities on the player thread
     * @param primary server-band renderer
     * @param packets packet fallback shared with join and quit handling
     * @param serverProfile detected server profile
     */
    public ClientAwareBallRenderer(
            Plugin plugin,
            PlatformScheduler scheduler,
            BallRenderer primary,
            PacketArmorStandBallRenderer packets,
            CapabilityProfile serverProfile) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.primary = Objects.requireNonNull(primary, "primary");
        this.packets = Objects.requireNonNull(packets, "packets");
        this.serverProfile = Objects.requireNonNull(serverProfile, "serverProfile");
        this.primaryIsPacket = primary instanceof PacketArmorStandBallRenderer;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public BallDisplay spawn(org.bukkit.Location location, BallSnapshot snapshot) {
        BallDisplay display = primary.spawn(location, snapshot);
        displays.put(display.id(), display);
        if (!primaryIsPacket) {
            packets.spawnOverlay(display, location);
            applyViewerVisuals(display);
        }
        return display;
    }

    @Override
    public void update(BallDisplay display, org.bukkit.Location location, BallSnapshot snapshot) {
        primary.update(display, location, snapshot);
        if (!primaryIsPacket) {
            packets.update(display, location, snapshot);
        }
    }

    @Override
    public void remove(BallDisplay display) {
        displays.remove(display.id());
        packets.remove(display);
        primary.remove(display);
    }

    @Override
    public void removeAll() {
        displays.clear();
        packets.removeAll();
        primary.removeAll();
    }

    @Override
    public int liveCount() {
        return primary.liveCount();
    }

    @Override
    public List<Entity> trackedEntities(BallDisplay display) {
        return primary.trackedEntities(display);
    }

    /**
     * Unregisters join and quit listeners.
     */
    public void shutdown() {
        HandlerList.unregisterAll(this);
        removeAll();
    }

    /**
     * Reapplies per-client visuals after a player joins or changes world.
     *
     * @param player viewer
     */
    public void refresh(Player player) {
        Objects.requireNonNull(player, "player");
        if (primaryIsPacket) {
            packets.show(player);
            return;
        }
        for (BallDisplay display : displays.values()) {
            applyViewerVisuals(player, display);
        }
    }

    /**
     * Handles a joining player.
     *
     * @param event join event
     */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        refresh(event.getPlayer());
    }

    /**
     * Drops packet copies when a player leaves.
     *
     * @param event quit event
     */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        packets.hide(event.getPlayer());
    }

    /**
     * Rebuilds packet copies after a world change.
     *
     * @param event world-change event
     */
    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        packets.hide(event.getPlayer());
        refresh(event.getPlayer());
    }

    private void applyViewerVisuals(BallDisplay display) {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            applyViewerVisuals(player, display);
        }
    }

    private void applyViewerVisuals(Player player, BallDisplay display) {
        CapabilityProfile client = ClientVersionProbe.profile(player, serverProfile);
        boolean clientNeedsFallback = serverProfile.itemDisplay() && !client.itemDisplay();
        List<Entity> entities = primary.trackedEntities(display);
        scheduler.runOn(player, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (clientNeedsFallback) {
                for (Entity entity : entities) {
                    player.hideEntity(plugin, entity);
                }
                packets.show(player, display);
                return;
            }
            for (Entity entity : entities) {
                player.showEntity(plugin, entity);
            }
            packets.hide(player, display);
        });
    }
}
