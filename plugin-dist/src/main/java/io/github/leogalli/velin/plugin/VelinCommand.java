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
            sender.sendMessage("Velin association football. Subcommands: version, ball, admin arena, admin setup");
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
        if ("admin".equals(sub)) {
            executeAdmin(sender, args);
            return;
        }
        sender.sendMessage("Unknown subcommand. Use /velin help.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        execute(sender, args);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            return prefix(args[0], List.of("help", "version", "ball", "admin"));
        }
        if (args.length == 2 && "admin".equalsIgnoreCase(args[0])) {
            return prefix(args[1], List.of("arena", "setup"));
        }
        if (args.length == 3 && "admin".equalsIgnoreCase(args[0]) && "setup".equalsIgnoreCase(args[1]) && plugin.arenas() != null) {
            List<String> ids = new ArrayList<>();
            plugin.arenas().registry().loaded().forEach(arena -> ids.add(arena.arena().id().value()));
            return prefix(args[2], ids);
        }
        if (args.length == 3 && "admin".equalsIgnoreCase(args[0]) && "arena".equalsIgnoreCase(args[1])) {
            return prefix(args[2], List.of("list", "validate", "reload"));
        }
        if (args.length == 4
                && "admin".equalsIgnoreCase(args[0])
                && "arena".equalsIgnoreCase(args[1])
                && "validate".equalsIgnoreCase(args[2])
                && plugin.arenas() != null) {
            List<String> ids = new ArrayList<>();
            plugin.arenas().registry().loaded().forEach(arena -> ids.add(arena.arena().id().value()));
            return prefix(args[3], ids);
        }
        return List.of();
    }

    private void executeAdmin(CommandSender sender, String[] args) {
        if (args.length >= 2 && "setup".equalsIgnoreCase(args[1])) {
            executeSetup(sender, args);
            return;
        }
        if (!sender.hasPermission("velin.admin")) {
            sender.sendMessage("You do not have permission to use Velin admin commands.");
            return;
        }
        if (args.length < 3 || !"arena".equalsIgnoreCase(args[1])) {
            sender.sendMessage("Usage: /velin admin arena <list|validate|reload> or /velin admin setup <arena>");
            return;
        }
        ArenaRuntime arenas = plugin.arenas();
        if (arenas == null || !arenas.ready()) {
            sender.sendMessage("Arenas are still loading.");
            return;
        }
        String action = args[2].toLowerCase(Locale.ROOT);
        if ("list".equals(action)) {
            arenas.listLines().forEach(sender::sendMessage);
            return;
        }
        if ("validate".equals(action)) {
            if (args.length < 4) {
                sender.sendMessage("Usage: /velin admin arena validate <arena>");
                return;
            }
            arenas.validate(args[3], lines -> lines.forEach(sender::sendMessage));
            return;
        }
        if ("reload".equals(action)) {
            if (!sender.hasPermission("velin.admin.reload")) {
                sender.sendMessage("You do not have permission to reload arenas.");
                return;
            }
            arenas.reload(sender::sendMessage);
            return;
        }
        sender.sendMessage("Usage: /velin admin arena <list|validate|reload>");
    }

    private void executeSetup(CommandSender sender, String[] args) {
        ArenaSetupRuntime setup = plugin.setup();
        ArenaRuntime arenas = plugin.arenas();
        if (setup == null || arenas == null || !arenas.ready()) {
            sender.sendMessage("Arenas are still loading.");
            return;
        }
        if (args.length < 3) {
            sender.sendMessage("Usage: /velin admin setup <arena>");
            setup.statusLines().forEach(sender::sendMessage);
            return;
        }
        setup.begin(sender, args[2]);
    }

    private static List<String> prefix(String raw, List<String> options) {
        String prefix = raw.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                matches.add(option);
            }
        }
        return matches;
    }
}
