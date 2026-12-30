package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaDraft;
import io.github.leogalli.velin.core.arena.ArenaPoint;
import io.github.leogalli.velin.core.arena.ArenaPose;
import io.github.leogalli.velin.core.arena.ArenaSetupBoard;
import io.github.leogalli.velin.core.arena.ArenaSetupSession;
import io.github.leogalli.velin.core.arena.FailedArenaFile;
import io.github.leogalli.velin.core.arena.LoadedArena;
import io.github.leogalli.velin.core.arena.SetupStep;
import io.github.leogalli.velin.core.arena.VisualLayer;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Runtime owner of the command-guided arena setup wizard, wand, and visualizers.
 */
final class ArenaSetupRuntime implements Listener {

    static final String WAND_NAME = "Velin Arena Wand";

    private final Plugin plugin;
    private final PlatformScheduler scheduler;
    private final ArenaRuntime arenas;
    private final ArenaSetupBoard board = new ArenaSetupBoard();
    private final ArenaVisualizer visualizer;
    private final NamespacedKey wandKey;

    ArenaSetupRuntime(Plugin plugin, PlatformScheduler scheduler, ArenaRuntime arenas) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.arenas = Objects.requireNonNull(arenas, "arenas");
        this.visualizer = new ArenaVisualizer(plugin, scheduler);
        this.wandKey = new NamespacedKey(plugin, "arena_wand");
    }

    void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    void shutdown() {
        for (ArenaSetupSession session : board.endAll()) {
            Player player = Bukkit.getPlayer(session.playerId());
            if (player != null) {
                scheduler.runOn(player, () -> takeWand(player));
            }
        }
        visualizer.stopAll();
        plugin.getLogger().info("Removed setup visualizers");
    }

    List<String> statusLines() {
        return board.statusLines();
    }

    void begin(CommandSender sender, String arenaIdText) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Arena setup requires a player.");
            statusLines().forEach(sender::sendMessage);
            return;
        }
        if (!player.hasPermission("velin.admin.setup")) {
            player.sendMessage("You do not have permission to set up arenas.");
            return;
        }
        ArenaId arenaId;
        try {
            arenaId = ArenaId.of(arenaIdText);
        } catch (IllegalArgumentException exception) {
            player.sendMessage(exception.getMessage());
            return;
        }
        for (FailedArenaFile failed : arenas.registry().failed()) {
            String stem = failed.fileName();
            int dot = stem.lastIndexOf('.');
            String id = (dot < 0 ? stem : stem.substring(0, dot)).toLowerCase(Locale.ROOT);
            if (id.equals(arenaId.value())) {
                player.sendMessage("Arena file " + failed.fileName() + " failed to load: " + failed.reason());
                return;
            }
        }
        ArenaDraft draft;
        Optional<LoadedArena> loaded = arenas.registry().find(arenaId);
        if (loaded.isPresent()) {
            draft = ArenaDraft.from(loaded.get().arena());
        } else {
            draft = new ArenaDraft(arenaId, player.getWorld().getName());
        }
        if (!arenas.ready()) {
            player.sendMessage("Arenas are still loading.");
            return;
        }
        ArenaSetupSession session = new ArenaSetupSession(player.getUniqueId(), draft);
        Optional<String> refused = board.start(session);
        if (refused.isPresent()) {
            player.sendMessage(refused.get());
            return;
        }
        giveWand(player);
        refresh(player, session);
        session.prompt().forEach(player::sendMessage);
        player.sendMessage("Wand: left click sets a point, right click undoes, sneak-right click cycles layers.");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Optional<ArenaSetupSession> session = board.byPlayer(player.getUniqueId());
        if (session.isEmpty()) {
            return;
        }
        String text = PaperPlainText.plain(event.message());
        if (!session.get().consumesChat(text)) {
            return;
        }
        event.setCancelled(true);
        scheduler.runOn(player, () -> handleChat(player, text));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!isWand(event.getItem())) {
            return;
        }
        Optional<ArenaSetupSession> session = board.byPlayer(player.getUniqueId());
        if (session.isEmpty()) {
            event.setCancelled(true);
            takeWand(player);
            return;
        }
        event.setCancelled(true);
        Action action = event.getAction();
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            place(player, session.get(), event.getClickedBlock());
            return;
        }
        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            if (player.isSneaking()) {
                VisualLayer layer = session.get().cycleLayer();
                player.sendMessage("Visualizer layer " + layer.name() + ".");
            } else {
                session.get().undoLast().forEach(player::sendMessage);
            }
            refresh(player, session.get());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (isWand(event.getPlayer().getInventory().getItemInMainHand())
                && board.byPlayer(event.getPlayer().getUniqueId()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (isWand(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        endSession(event.getPlayer(), true);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (board.byPlayer(event.getPlayer().getUniqueId()).isEmpty()) {
            takeWand(event.getPlayer());
        }
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        String worldName = event.getWorld().getName();
        visualizer.stopWorld(worldName);
        for (Player player : List.copyOf(Bukkit.getOnlinePlayers())) {
            board.byPlayer(player.getUniqueId()).ifPresent(session -> {
                if (worldName.equals(session.draft().worldName())) {
                    endSession(player, true);
                    player.sendMessage("Setup ended because world " + worldName + " unloaded.");
                }
            });
        }
    }

    private void handleChat(Player player, String text) {
        Optional<ArenaSetupSession> current = board.byPlayer(player.getUniqueId());
        if (current.isEmpty() || !player.isOnline()) {
            return;
        }
        ArenaSetupSession session = current.get();
        String command = text.trim().toLowerCase(Locale.ROOT);
        if ("cancel".equals(command)) {
            endSession(player, true);
            player.sendMessage("Setup cancelled.");
            return;
        }
        if ("save".equals(command) || "enable".equals(command)) {
            save(player, session, "enable".equals(command));
            return;
        }
        if ("next".equals(command)
                && session.step() == SetupStep.SURFACE
                && session.draft().surfaceY() == null) {
            session.acceptStandingSurface(player.getLocation().getY()).forEach(player::sendMessage);
        }
        session.chat(text).forEach(player::sendMessage);
        refresh(player, session);
    }

    private void place(Player player, ArenaSetupSession session, Block clicked) {
        if (!player.getWorld().getName().equals(session.draft().worldName())) {
            player.sendMessage("Stand in world " + session.draft().worldName() + " to place setup points.");
            return;
        }
        Location location = clicked == null
                ? player.getLocation()
                : clicked.getLocation().add(0.5, 1.0, 0.5);
        if (session.step() == SetupStep.SURFACE) {
            location = player.getLocation();
        }
        ArenaPose pose = new ArenaPose(
                new ArenaPoint(location.getX(), location.getY(), location.getZ()),
                player.getLocation().getYaw(),
                player.getLocation().getPitch());
        session.place(pose).forEach(player::sendMessage);
        refresh(player, session);
    }

    private void save(Player player, ArenaSetupSession session, boolean enableRequested) {
        ArenaSetupSession.SaveResult preview = session.save(enableRequested, null);
        if (preview.arena().isEmpty()) {
            player.sendMessage("Arena is incomplete and cannot be saved:");
            preview.validation().failures().forEach(line -> player.sendMessage("- " + line));
            return;
        }
        if (enableRequested && !preview.validation().valid()) {
            player.sendMessage("Enable refused because validation failed:");
            preview.validation().failures().forEach(line -> player.sendMessage("- " + line));
        }
        Arena arena = preview.arena().orElseThrow();
        arenas.saveSetup(arena, enableRequested && preview.validation().valid(), lines -> scheduler.runOn(player, () -> {
            lines.forEach(player::sendMessage);
            boolean saved = lines.stream().anyMatch(line -> line.startsWith("Saved"));
            if (saved) {
                endSession(player, true);
            }
        }));
    }

    private void refresh(Player player, ArenaSetupSession session) {
        visualizer.show(player, session.draft(), session.layer());
    }

    private void endSession(Player player, boolean takeWand) {
        board.end(player.getUniqueId());
        visualizer.stop(player.getUniqueId());
        if (takeWand && player.isOnline()) {
            takeWand(player);
        }
    }

    private void giveWand(Player player) {
        takeWand(player);
        ItemStack wand = new ItemStack(Material.BLAZE_ROD);
        ItemMeta meta = wand.getItemMeta();
        if (meta != null) {
            PaperPlainText.itemName(meta, WAND_NAME);
            meta.getPersistentDataContainer().set(wandKey, PersistentDataType.BYTE, (byte) 1);
            wand.setItemMeta(meta);
        }
        player.getInventory().addItem(wand);
    }

    private void takeWand(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (isWand(contents[slot])) {
                player.getInventory().setItem(slot, null);
            }
        }
    }

    private boolean isWand(ItemStack item) {
        if (item == null || item.getType() != Material.BLAZE_ROD || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(wandKey, PersistentDataType.BYTE);
    }
}
