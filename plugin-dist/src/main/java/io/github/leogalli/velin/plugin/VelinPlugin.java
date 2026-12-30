package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.api.arena.ArenaService;
import io.github.leogalli.velin.api.match.MatchService;
import io.github.leogalli.velin.core.ball.TrainingBallRuntime;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.platform.legacy.BukkitPlatformScheduler;
import io.github.leogalli.velin.platform.legacy.PacketEventsRuntime;
import io.github.leogalli.velin.platform.legacy.capability.CapabilityBand;
import io.github.leogalli.velin.platform.legacy.capability.ClientVersionProbe;
import io.github.leogalli.velin.platform.legacy.capability.MinecraftVersion;
import io.github.leogalli.velin.platform.legacy.render.ClientAwareBallRenderer;
import io.github.leogalli.velin.platform.paper.PaperPlatformScheduler;
import io.papermc.paper.ServerBuildInfo;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Velin bootstrap plugin. Loads bundled PacketEvents, detects the capability
 * band, selects a ball renderer, and registers {@code /velin version}.
 */
public final class VelinPlugin extends JavaPlugin {

    /**
     * Creates the plugin instance loaded by the server.
     */
    public VelinPlugin() {
    }

    private PlatformScheduler scheduler;
    private ClientAwareBallRenderer renderer;
    private TrainingBallRuntime trainingBall;
    private BallRendererFactory.Selection selection;
    private ArenaRuntime arenas;
    private ArenaSetupRuntime setup;
    private PlayerControlRuntime controls;
    private RulesRuntime rules;
    private MatchRuntime matches;
    private volatile boolean acceptingCommands;

    @Override
    public void onLoad() {
        PacketEventsRuntime.load(this);
    }

    @Override
    public void onEnable() {
        acceptingCommands = true;
        PacketEventsRuntime.init(this);
        scheduler = createScheduler();
        MinecraftVersion serverVersion = detectServerVersion();
        selection = BallRendererFactory.create(this, scheduler, serverVersion);
        renderer = selection.renderer();
        trainingBall = new TrainingBallRuntime(scheduler, renderer);
        AtomicReference<MatchRuntime> matchRef = new AtomicReference<>();
        arenas = new ArenaRuntime(
                getDataFolder().toPath(),
                scheduler,
                getLogger(),
                arenaId -> {
                    MatchRuntime runtime = matchRef.get();
                    return runtime != null && runtime.coordinator().activeMatch(arenaId).isPresent();
                });
        rules = new RulesRuntime(this, scheduler, arenas);
        rules.start();
        matches = new MatchRuntime(this, scheduler, arenas, renderer, rules);
        matchRef.set(matches);
        matches.start();
        setup = new ArenaSetupRuntime(this, scheduler, arenas);
        setup.start();
        controls = new PlayerControlRuntime(this, new ArenaTrainingRuntime(this, scheduler, renderer, arenas));
        controls.start();
        Bukkit.getServicesManager().register(ArenaService.class, arenas.service(), this, ServicePriority.Normal);
        Bukkit.getServicesManager().register(MatchService.class, matches.service(), this, ServicePriority.Normal);
        registerCommands();
        arenas.load(() -> getLogger().info("Arenas ready"));
        logWorldSurfaces();
        getLogger().info("Velin " + getPluginMeta().getVersion() + " enabled");
        getLogger().info("Capability band: " + selection.profile().band().label());
        getLogger().info("PacketEvents: " + PacketEventsRuntime.statusLine());
    }

    @Override
    public void onDisable() {
        acceptingCommands = false;
        Bukkit.getServicesManager().unregisterAll(this);
        if (setup != null) {
            setup.shutdown();
        }
        if (controls != null) {
            controls.shutdown();
        }
        if (matches != null) {
            matches.shutdown();
        }
        if (rules != null) {
            rules.shutdown();
        }
        if (arenas != null) {
            arenas.shutdown();
        }
        if (trainingBall != null) {
            trainingBall.shutdown();
        }
        if (renderer != null) {
            renderer.shutdown();
            getLogger().info("Removed ball displays, remaining=" + renderer.liveCount());
        }
        PacketEventsRuntime.terminate();
        getLogger().info("PacketEvents terminated");
        if (scheduler != null) {
            scheduler.cancelAll();
        }
        getLogger().info("Velin disabled");
    }

    boolean acceptingCommands() {
        return acceptingCommands;
    }

    ArenaRuntime arenas() {
        return arenas;
    }

    ArenaSetupRuntime setup() {
        return setup;
    }

    PlayerControlRuntime controls() {
        return controls;
    }

    MatchRuntime matches() {
        return matches;
    }

    RulesRuntime rules() {
        return rules;
    }

    void spawnTrainingBall(CommandSender sender) {
        World world = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().getFirst();
        if (world == null) {
            sender.sendMessage("No world is loaded.");
            return;
        }
        Location spawn = world.getSpawnLocation().clone();
        scheduler.runAt(spawn, () -> {
            boolean spawned = trainingBall.spawn(spawn);
            scheduler.runGlobal(() -> {
                if (spawned) {
                    getLogger().info("Spawned test ball display");
                    sender.sendMessage("Spawned test ball display.");
                } else {
                    sender.sendMessage("A test ball is already spawned.");
                }
            });
        });
    }

    String versionLine() {
        ServerBuildInfo build = ServerBuildInfo.buildInfo();
        boolean folia = foliaPresent();
        boolean regionized = scheduler instanceof PaperPlatformScheduler;
        return "Velin "
                + getPluginMeta().getVersion()
                + " | Server: "
                + build.brandName()
                + " "
                + build.minecraftVersionName()
                + " | Folia: "
                + folia
                + " | Scheduler: "
                + (regionized ? "Paper regionized" : "Bukkit main thread")
                + " | Capability: "
                + selection.profile().band().label()
                + " | Adapter: "
                + selection.adapter().id()
                + " | Visual: "
                + selection.profile().visual()
                + " | PacketEvents: "
                + PacketEventsRuntime.statusLine()
                + " | Resource pack: not configured";
    }

    String versionLine(CommandSender sender) {
        String line = versionLine();
        if (sender instanceof Player player) {
            MinecraftVersion client = ClientVersionProbe.version(player);
            if (client != null) {
                line += " | Client: " + client + " " + CapabilityBand.of(client).label();
            }
        }
        return line;
    }

    private void logWorldSurfaces() {
        for (World world : Bukkit.getWorlds()) {
            Location spawn = world.getSpawnLocation();
            double surface = world.getHighestBlockYAt(spawn) + 1.0;
            getLogger().info("World "
                    + world.getName()
                    + " spawn "
                    + spawn.getX()
                    + ","
                    + spawn.getY()
                    + ","
                    + spawn.getZ()
                    + " surface Y "
                    + surface);
        }
    }

    private PlatformScheduler createScheduler() {
        if (paperSchedulersPresent()) {
            return new PaperPlatformScheduler(this);
        }
        return new BukkitPlatformScheduler(this);
    }

    private void registerCommands() {
        VelinCommand command = new VelinCommand(this);
        if (paperCommandsPresent()) {
            PaperCommandRegistrar.register(this, command);
            return;
        }
        PluginCommand pluginCommand = getCommand("velin");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }
    }

    private static MinecraftVersion detectServerVersion() {
        try {
            return MinecraftVersion.parse(Bukkit.getMinecraftVersion());
        } catch (IllegalArgumentException | NoSuchMethodError exception) {
            return MinecraftVersion.parse(Bukkit.getBukkitVersion());
        }
    }

    private static boolean foliaPresent() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException exception) {
            return false;
        }
    }

    private static boolean paperSchedulersPresent() {
        try {
            Bukkit.getServer().getClass().getMethod("getGlobalRegionScheduler");
            return true;
        } catch (NoSuchMethodException exception) {
            return false;
        }
    }

    private static boolean paperCommandsPresent() {
        try {
            Class.forName("io.papermc.paper.command.brigadier.Commands");
            return true;
        } catch (ClassNotFoundException exception) {
            return false;
        }
    }
}
