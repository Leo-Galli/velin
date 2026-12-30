package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.TacticalRole;
import io.github.leogalli.velin.core.control.ShotMode;
import io.github.leogalli.velin.core.match.MatchActionResult;
import io.github.leogalli.velin.core.match.MatchFormats;
import io.github.leogalli.velin.core.match.PartyManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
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
            sender.sendMessage("Velin association football. Subcommands: version, ball, kick, keeper, join, leave, queue, spectate, party, admin arena, admin setup, admin training, admin rules");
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
        if ("kick".equals(sub)) {
            executeKick(sender, args);
            return;
        }
        if ("keeper".equals(sub)) {
            executeKeeper(sender);
            return;
        }
        if ("join".equals(sub)) {
            executeJoin(sender, args);
            return;
        }
        if ("leave".equals(sub)) {
            executeLeave(sender);
            return;
        }
        if ("queue".equals(sub)) {
            executeQueue(sender, args);
            return;
        }
        if ("spectate".equals(sub)) {
            executeSpectate(sender, args);
            return;
        }
        if ("party".equals(sub)) {
            executeParty(sender, args);
            return;
        }
        if ("admin".equals(sub)) {
            executeAdmin(sender, args);
            return;
        }
        sender.sendMessage("Unknown subcommand. Use /velin help.");
    }

    private void executeKick(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can kick the ball.");
            return;
        }
        if (args.length < 3) {
            player.sendMessage("Usage: /velin kick <DRIVEN|FINESSE|LOFTED|CHIP> <charge 0..1>");
            return;
        }
        ShotMode mode = ShotMode.parse(args[1]);
        if (mode == null) {
            player.sendMessage("Unknown shot mode. Use DRIVEN, FINESSE, LOFTED, or CHIP.");
            return;
        }
        double charge;
        try {
            charge = Double.parseDouble(args[2]);
        } catch (NumberFormatException exception) {
            player.sendMessage("Charge must be a number between 0 and 1.");
            return;
        }
        PlayerControlRuntime controls = plugin.controls();
        if (controls == null || !controls.trainingActive()) {
            player.sendMessage("No training session is active. Start one with /velin admin training <arena>.");
            return;
        }
        controls.debugKick(player, mode, Math.max(0.0, Math.min(1.0, charge)));
    }

    private void executeJoin(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can join a match.");
            return;
        }
        MatchRuntime runtime = plugin.matches();
        if (runtime == null) {
            sender.sendMessage("Matches are not ready.");
            return;
        }
        MatchActionResult result;
        if (args.length >= 2) {
            MatchFormat format = MatchFormats.parse(args[1]);
            if (format != null) {
                result = runtime.coordinator().joinQueue(player.getUniqueId(), format);
            } else {
                ArenaId arenaId;
                try {
                    arenaId = ArenaId.of(args[1]);
                } catch (IllegalArgumentException exception) {
                    player.sendMessage("Unknown arena or format '" + args[1] + "'. Formats: " + MatchFormats.listIds() + ".");
                    return;
                }
                result = runtime.coordinator().join(player.getUniqueId(), arenaId);
            }
        } else {
            result = runtime.coordinator().quickJoin(player.getUniqueId());
        }
        player.sendMessage(result.message());
        if (result.accepted()) {
            runtime.coordinator().matchByPlayer(player.getUniqueId())
                    .ifPresent(snapshot -> runtime.teleportAfterAttach(player, snapshot.arenaId()));
        }
    }

    private void executeLeave(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can leave a match.");
            return;
        }
        MatchRuntime runtime = plugin.matches();
        if (runtime == null) {
            sender.sendMessage("Matches are not ready.");
            return;
        }
        boolean attached = runtime.coordinator().matchByPlayer(player.getUniqueId()).isPresent();
        MatchActionResult result = runtime.coordinator().leave(player.getUniqueId());
        player.sendMessage(result.message());
        if (result.accepted() && attached) {
            runtime.sendToWorldSpawn(player);
        }
        if (result.accepted()) {
            runtime.stopSpectating(player.getUniqueId());
        }
    }

    private void executeQueue(CommandSender sender, String[] args) {
        MatchRuntime runtime = plugin.matches();
        if (runtime == null) {
            sender.sendMessage("Matches are not ready.");
            return;
        }
        if (args.length == 1) {
            sender.sendMessage("Queue status:");
            runtime.coordinator().queueLines().forEach(sender::sendMessage);
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can change queue status.");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if ("leave".equals(action)) {
            player.sendMessage(runtime.coordinator().leave(player.getUniqueId()).message());
            return;
        }
        MatchFormat format = MatchFormats.parse(args[1]);
        if (format == null) {
            player.sendMessage("Unknown format. Use one of: " + MatchFormats.listIds() + ".");
            return;
        }
        if (args.length >= 3) {
            TacticalRole role;
            try {
                role = TacticalRole.valueOf(args[2].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                player.sendMessage("Unknown role. Use GOALKEEPER, DEFENDER, MIDFIELDER, or FORWARD.");
                return;
            }
            runtime.coordinator().setPreferredRole(player.getUniqueId(), role);
        }
        MatchActionResult result = runtime.coordinator().joinQueue(player.getUniqueId(), format);
        player.sendMessage(result.message());
        if (result.accepted()) {
            runtime.coordinator().matchByPlayer(player.getUniqueId())
                    .ifPresent(snapshot -> runtime.teleportAfterAttach(player, snapshot.arenaId()));
        }
    }

    private void executeSpectate(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can spectate.");
            return;
        }
        if (args.length < 2) {
            player.sendMessage("Usage: /velin spectate <arena>");
            return;
        }
        ArenaId arenaId;
        try {
            arenaId = ArenaId.of(args[1]);
        } catch (IllegalArgumentException exception) {
            player.sendMessage(exception.getMessage());
            return;
        }
        MatchRuntime runtime = plugin.matches();
        if (runtime == null) {
            player.sendMessage("Matches are not ready.");
            return;
        }
        MatchActionResult result = runtime.coordinator().spectate(player.getUniqueId(), arenaId);
        player.sendMessage(result.message());
        if (result.accepted()) {
            runtime.teleportSpectator(player, arenaId);
        }
    }

    private void executeParty(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can use parties.");
            return;
        }
        MatchRuntime runtime = plugin.matches();
        if (runtime == null) {
            player.sendMessage("Matches are not ready.");
            return;
        }
        PartyManager parties = runtime.coordinator().parties();
        String action = args.length < 2 ? "info" : args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "create" -> player.sendMessage(parties.create(player.getUniqueId()).orElse("Party created."));
            case "leave" -> player.sendMessage(parties.leave(player.getUniqueId()).orElse("Left the party."));
            case "disband" -> player.sendMessage(parties.disband(player.getUniqueId()).orElse("Party disbanded."));
            case "join" -> {
                if (args.length < 3) {
                    player.sendMessage("Usage: /velin party join <player>");
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    player.sendMessage("Player '" + args[2] + "' is not online.");
                    return;
                }
                player.sendMessage(parties.join(player.getUniqueId(), target.getUniqueId())
                        .orElse("Added " + target.getName() + " to the party."));
            }
            case "info" -> {
                Optional<PartyManager.PartyView> party = parties.partyOf(player.getUniqueId());
                if (party.isEmpty()) {
                    player.sendMessage("You are not in a party. Use /velin party create.");
                } else {
                    player.sendMessage("Party size: " + party.get().members().size() + ", leader: "
                            + party.get().leader() + ".");
                }
            }
            default -> player.sendMessage("Usage: /velin party <create|join <player>|leave|disband|info>");
        }
    }

    private void executeKeeper(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can toggle goalkeeper mode.");
            return;
        }
        PlayerControlRuntime controls = plugin.controls();
        if (controls == null || !controls.trainingActive()) {
            player.sendMessage("No training session is active. Start one with /velin admin training <arena>.");
            return;
        }
        controls.toggleKeeper(player);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        execute(sender, args);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            return prefix(args[0], List.of("help", "version", "ball", "kick", "keeper", "join", "leave", "queue", "spectate", "party", "admin"));
        }
        if (args.length == 2 && "join".equalsIgnoreCase(args[0])) {
            List<String> options = new ArrayList<>();
            for (MatchFormat format : MatchFormat.values()) {
                options.add(format.id());
            }
            options.addAll(arenaIds());
            return prefix(args[1], options);
        }
        if (args.length == 2 && "queue".equalsIgnoreCase(args[0])) {
            List<String> options = new ArrayList<>();
            options.add("leave");
            for (MatchFormat format : MatchFormat.values()) {
                options.add(format.id());
            }
            return prefix(args[1], options);
        }
        if (args.length == 3 && "queue".equalsIgnoreCase(args[0])) {
            return prefix(args[2], List.of("goalkeeper", "defender", "midfielder", "forward"));
        }
        if (args.length == 2 && "spectate".equalsIgnoreCase(args[0])) {
            return prefix(args[1], arenaIds());
        }
        if (args.length == 2 && "party".equalsIgnoreCase(args[0])) {
            return prefix(args[1], List.of("create", "join", "leave", "disband", "info"));
        }
        if (args.length == 3 && "party".equalsIgnoreCase(args[0]) && "join".equalsIgnoreCase(args[1])) {
            List<String> names = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                names.add(online.getName());
            }
            return prefix(args[2], names);
        }
        if (args.length == 2 && "kick".equalsIgnoreCase(args[0])) {
            List<String> modes = new ArrayList<>();
            for (ShotMode mode : ShotMode.values()) {
                modes.add(mode.name().toLowerCase(Locale.ROOT));
            }
            return prefix(args[1], modes);
        }
        if (args.length == 2 && "admin".equalsIgnoreCase(args[0])) {
            return prefix(args[1], List.of("arena", "setup", "training", "rules"));
        }
        if (args.length == 3 && "admin".equalsIgnoreCase(args[0]) && "rules".equalsIgnoreCase(args[1]) && plugin.arenas() != null) {
            return prefix(args[2], arenaIds());
        }
        if (args.length == 4 && "admin".equalsIgnoreCase(args[0]) && "rules".equalsIgnoreCase(args[1])) {
            return prefix(args[3], List.of("status", "restart", "halftime", "shootout"));
        }
        if (args.length == 5
                && "admin".equalsIgnoreCase(args[0])
                && "rules".equalsIgnoreCase(args[1])
                && "restart".equalsIgnoreCase(args[3])) {
            return prefix(args[4], RulesRuntime.restartTypeNames());
        }
        if (args.length == 3 && "admin".equalsIgnoreCase(args[0]) && "training".equalsIgnoreCase(args[1]) && plugin.arenas() != null) {
            List<String> ids = new ArrayList<>();
            plugin.arenas().registry().loaded().forEach(arena -> ids.add(arena.arena().id().value()));
            return prefix(args[2], ids);
        }
        if (args.length == 4 && "admin".equalsIgnoreCase(args[0]) && "training".equalsIgnoreCase(args[1])) {
            return prefix(args[3], List.of("stop"));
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
        if (args.length >= 2 && "training".equalsIgnoreCase(args[1])) {
            executeTraining(sender, args);
            return;
        }
        if (args.length >= 2 && "rules".equalsIgnoreCase(args[1])) {
            executeRules(sender, args);
            return;
        }
        if (args.length < 3 || !"arena".equalsIgnoreCase(args[1])) {
            sender.sendMessage("Usage: /velin admin arena <list|validate|reload>, /velin admin setup <arena>, or /velin admin rules <arena>");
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

    private void executeTraining(CommandSender sender, String[] args) {
        PlayerControlRuntime controls = plugin.controls();
        ArenaRuntime arenas = plugin.arenas();
        if (controls == null || arenas == null || !arenas.ready()) {
            sender.sendMessage("Arenas are still loading.");
            return;
        }
        if (args.length < 3) {
            sender.sendMessage("Usage: /velin admin training <arena> [stop]");
            return;
        }
        if (args.length >= 4 && "stop".equalsIgnoreCase(args[3])) {
            controls.stopTraining(sender);
            return;
        }
        controls.startTraining(sender, args[2]);
    }

    private void executeRules(CommandSender sender, String[] args) {
        RulesRuntime rules = plugin.rules();
        ArenaRuntime arenas = plugin.arenas();
        if (rules == null || arenas == null || !arenas.ready()) {
            sender.sendMessage("Arenas are still loading.");
            return;
        }
        if (args.length < 3) {
            rules.list(sender);
            sender.sendMessage("Usage: /velin admin rules <arena> [status|restart <type>|halftime|shootout]");
            return;
        }
        String action = args.length >= 4 ? args[3].toLowerCase(Locale.ROOT) : "status";
        switch (action) {
            case "status" -> rules.status(sender, args[2]);
            case "halftime" -> rules.forceHalftime(sender, args[2]);
            case "shootout" -> rules.forceShootout(sender, args[2]);
            case "restart" -> {
                if (args.length < 5) {
                    sender.sendMessage("Usage: /velin admin rules <arena> restart <type>");
                    return;
                }
                rules.forceRestart(sender, args[2], args[4]);
            }
            default -> sender.sendMessage("Usage: /velin admin rules <arena> [status|restart <type>|halftime|shootout]");
        }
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

    private List<String> arenaIds() {
        List<String> ids = new ArrayList<>();
        ArenaRuntime arenas = plugin.arenas();
        if (arenas != null) {
            arenas.registry().loaded().forEach(arena -> ids.add(arena.arena().id().value()));
        }
        return ids;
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
