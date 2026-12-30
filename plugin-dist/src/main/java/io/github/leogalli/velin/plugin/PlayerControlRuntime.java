package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.core.control.ShotMode;
import io.github.leogalli.velin.physics.Vec3;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

/**
 * Registers player control listeners that route input to the arena training runtime.
 */
final class PlayerControlRuntime implements Listener {

    private final Plugin plugin;
    private final ArenaTrainingRuntime training;

    PlayerControlRuntime(Plugin plugin, ArenaTrainingRuntime training) {
        this.plugin = plugin;
        this.training = training;
    }

    /**
     * Registers listeners and logs the registration.
     */
    void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getLogger().info("Registered player control listeners");
    }

    /**
     * Unregisters listeners, stops the training ball session, and removes ball displays.
     */
    void shutdown() {
        HandlerList.unregisterAll(this);
        training.shutdown();
        plugin.getLogger().info("Unregistered player control listeners");
    }

    /**
     * Starts or stops the training session from the admin command.
     *
     * @param sender command sender
     * @param arenaIdText arena id
     */
    void startTraining(org.bukkit.command.CommandSender sender, String arenaIdText) {
        training.start(sender, arenaIdText);
    }

    /**
     * Stops the active training session.
     *
     * @param sender command sender
     */
    void stopTraining(org.bukkit.command.CommandSender sender) {
        training.stop(sender);
    }

    /**
     * Runs a debug kick with an explicit mode and charge.
     *
     * @param player player
     * @param mode shot mode
     * @param charge charge fraction
     */
    void debugKick(Player player, ShotMode mode, double charge) {
        training.debugKick(player, mode, charge, snapshot(player));
    }

    /**
     * Toggles goalkeeper mode for the active session.
     *
     * @param player player
     */
    void toggleKeeper(Player player) {
        training.toggleKeeper(player);
    }

    /**
     * Whether a training session is active.
     *
     * @return {@code true} when active
     */
    boolean trainingActive() {
        return training.active();
    }

    /**
     * Arena id of the active training session.
     *
     * @return arena id, or {@code null}
     */
    String activeArenaId() {
        return training.activeArenaId();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!training.accepts(player)) {
            return;
        }
        Action action = event.getAction();
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            training.handleLeftClick(player, snapshot(player));
            return;
        }
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            event.setCancelled(true);
            training.handleRightClick(player, snapshot(player));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!training.accepts(player) || !player.isSneaking()) {
            return;
        }
        event.setCancelled(true);
        training.cycleShotMode(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        training.removePlayer(event.getPlayer().getUniqueId());
    }

    private static ArenaTrainingRuntime.InputSnapshot snapshot(Player player) {
        Location location = player.getLocation();
        Vec3 feet = new Vec3(location.getX(), location.getY(), location.getZ());
        Vec3 look = fromVector(location.getDirection());
        Vec3 movement = fromVector(player.getVelocity()).scale(20.0);
        Vec3 forward = look.horizontal().normalized();
        if (forward.lengthSquared() < 0.5) {
            forward = new Vec3(0.0, 0.0, 1.0);
        }
        Vec3 right = Vec3.UP.cross(forward).normalized();
        double strafe = 0.0;
        Vec3 horizontalMovement = movement.horizontal();
        if (horizontalMovement.length() > 1.0e-4) {
            strafe = horizontalMovement.normalized().dot(right);
        }
        int ping = 0;
        try {
            ping = player.getPing();
        } catch (NoSuchMethodError exception) {
            ping = 0;
        }
        return new ArenaTrainingRuntime.InputSnapshot(
                player.getUniqueId(),
                feet,
                look,
                movement,
                strafe,
                isOnGround(player),
                player.isSprinting(),
                player.isSneaking(),
                ping);
    }

    private static boolean isOnGround(Player player) {
        Location below = player.getLocation().subtract(0.0, 0.05, 0.0);
        return !below.getBlock().isPassable();
    }

    private static Vec3 fromVector(org.bukkit.util.Vector vector) {
        return new Vec3(vector.getX(), vector.getY(), vector.getZ());
    }
}
