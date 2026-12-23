package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.core.ball.TrainingBallRuntime;
import io.github.leogalli.velin.core.platform.BallRenderer;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.platform.legacy.BukkitPlatformScheduler;
import io.github.leogalli.velin.platform.paper.PaperBallRenderer;
import io.github.leogalli.velin.platform.paper.PaperPlatformScheduler;
import io.papermc.paper.ServerBuildInfo;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Velin bootstrap plugin. Enables the Folia-aware scheduler, the Paper ball
 * renderer, {@code /velin version}, and a training ball used to prove display
 * cleanup on disable.
 */
public final class VelinPlugin extends JavaPlugin {

    /**
     * Creates the plugin instance loaded by the server.
     */
    public VelinPlugin() {
    }

    private PlatformScheduler scheduler;
    private BallRenderer renderer;
    private TrainingBallRuntime trainingBall;
    private volatile boolean acceptingCommands;

    @Override
    public void onEnable() {
        acceptingCommands = true;
        scheduler = createScheduler();
        renderer = new PaperBallRenderer(scheduler);
        trainingBall = new TrainingBallRuntime(scheduler, renderer);
        registerCommands();
        getLogger().info("Velin " + getPluginMeta().getVersion() + " enabled");
    }

    @Override
    public void onDisable() {
        acceptingCommands = false;
        if (trainingBall != null) {
            trainingBall.shutdown();
        }
        if (renderer != null) {
            renderer.removeAll();
            getLogger().info("Removed ball displays, remaining=" + renderer.liveCount());
        }
        if (scheduler != null) {
            scheduler.cancelAll();
        }
        getLogger().info("Velin disabled");
    }

    boolean acceptingCommands() {
        return acceptingCommands;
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
        boolean folia = build.isBrandCompatible(Key.key("papermc", "folia"));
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
                + " | Capability: ItemDisplay interpolation"
                + " | PacketEvents: not bundled"
                + " | Resource pack: not configured";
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
