package io.github.leogalli.velin.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/**
 * Root {@code /velin} command with aliases {@code /vl} and {@code /football}.
 */
public final class VelinCommand implements CommandExecutor, TabCompleter {

    private final VelinPlugin plugin;

    /**
     * Creates the command dispatcher.
     *
     * @param plugin owning plugin
     */
    public VelinCommand(VelinPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * Executes a {@code /velin} invocation from Bukkit or Paper.
     *
     * @param sender command sender
     * @param args arguments after the root label
     */
    public void execute(CommandSender sender, String[] args) {
        if (!plugin.acceptingCommands()) {
            sender.sendMessage("Velin is shutting down.");
            return;
        }
        if (args.length == 0 || "help".equalsIgnoreCase(args[0])) {
            sender.sendMessage("Velin association football. Subcommands: version, ball");
            return;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if ("version".equals(sub)) {
            sender.sendMessage(plugin.versionLine(sender));
            return;
        }
        if ("ball".equals(sub)) {
            if (!sender.hasPermission("velin.admin")) {
                sender.sendMessage("You do not have permission to spawn a test ball.");
                return;
            }
            plugin.spawnTrainingBall(sender);
            return;
        }
        sender.sendMessage("Unknown subcommand. Use /velin version.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        execute(sender, args);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : List.of("help", "version", "ball")) {
            if (option.startsWith(prefix)) {
                matches.add(option);
            }
        }
        return matches;
    }
}
