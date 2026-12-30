package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchPhase;
import io.github.leogalli.velin.api.match.TeamSide;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.GoalEnd;
import io.github.leogalli.velin.core.arena.LoadedArena;
import io.github.leogalli.velin.core.match.ArenaMatch;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.core.rules.MatchClock;
import io.github.leogalli.velin.core.rules.PitchPoint;
import io.github.leogalli.velin.core.rules.RefereeCue;
import io.github.leogalli.velin.core.rules.RestartPlan;
import io.github.leogalli.velin.core.rules.RestartPlanner;
import io.github.leogalli.velin.core.rules.RestartType;
import io.github.leogalli.velin.core.rules.RulesEngine;
import io.github.leogalli.velin.core.rules.RulesSettings;
import io.github.leogalli.velin.core.rules.SideState;
import io.github.leogalli.velin.physics.PlayOutcome;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Bukkit-facing rules runtime: owns one rules engine per active arena match,
 * advances match clocks, exposes admin status and force-restart controls, and
 * plays vanilla referee cues until the resource pack delivers synthesized
 * whistles.
 */
final class RulesRuntime {

    private static final int TICKS_PER_SECOND = 20;

    private final Plugin plugin;
    private final PlatformScheduler scheduler;
    private final ArenaRuntime arenas;
    private final Map<ArenaId, RulesEngine> engines = new ConcurrentHashMap<>();
    private final Map<ArenaId, Integer> tickCounters = new ConcurrentHashMap<>();

    RulesRuntime(Plugin plugin, PlatformScheduler scheduler, ArenaRuntime arenas) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.arenas = Objects.requireNonNull(arenas, "arenas");
    }

    /**
     * Logs rules service registration.
     */
    void start() {
        plugin.getLogger().info("Registered football rules services");
    }

    /**
     * Stops every rules engine and clears timers.
     */
    void shutdown() {
        engines.clear();
        tickCounters.clear();
        plugin.getLogger().info("Stopped football rules services");
    }

    /**
     * Creates a fresh rules engine for a started match.
     *
     * @param match live match
     */
    void onMatchStart(ArenaMatch match) {
        Objects.requireNonNull(match, "match");
        LoadedArena loaded = arenas.registry().find(match.arenaId()).orElse(null);
        if (loaded == null) {
            return;
        }
        RulesSettings settings = RulesSettings.forPreset(loaded.arena().rulesPreset());
        RulesEngine engine = new RulesEngine(loaded.arena(), settings);
        engine.startMatch();
        engines.put(match.arenaId(), engine);
        tickCounters.put(match.arenaId(), 0);
        plugin.getLogger().info("Rules engine active on arena "
                + match.arenaId().value()
                + " preset="
                + settings.preset().name());
    }

    /**
     * Removes the rules engine for an ended match.
     *
     * @param arenaId arena id
     */
    void onMatchEnd(ArenaId arenaId) {
        Objects.requireNonNull(arenaId, "arenaId");
        engines.remove(arenaId);
        tickCounters.remove(arenaId);
    }

    /**
     * Advances the clock and stoppage tally for an active match once per tick.
     *
     * @param arenaId arena id
     * @param phase current lifecycle phase
     */
    void tickMatch(ArenaId arenaId, MatchPhase phase) {
        RulesEngine engine = engines.get(arenaId);
        if (engine == null) {
            return;
        }
        int ticks = tickCounters.merge(arenaId, 1, Integer::sum);
        if (ticks % TICKS_PER_SECOND != 0) {
            return;
        }
        if (phase == MatchPhase.IN_PLAY) {
            engine.clock().tickInPlay();
        } else if ((phase == MatchPhase.RESTART || phase == MatchPhase.GOAL_PAUSE)
                && engine.settings().preset() == RulesPreset.OFFICIAL) {
            engine.clock().addStoppageDelay();
        }
        if (engine.clock().isPeriodExpired()) {
            plugin.getLogger().info("Clock period expired on arena "
                    + arenaId.value()
                    + " period="
                    + engine.clock().label());
        }
    }

    /**
     * Prints rules status for one arena.
     *
     * @param sender command sender
     * @param arenaIdText arena id text
     */
    void status(CommandSender sender, String arenaIdText) {
        RulesEngine engine = resolveEngine(sender, arenaIdText);
        if (engine == null) {
            return;
        }
        RulesSettings settings = engine.settings();
        MatchClock clock = engine.clock();
        SideState sides = engine.sides();
        for (String line : statusLines(engine)) {
            sender.sendMessage(line);
        }
        plugin.getLogger().info("Rules status arena="
                + engine.arena().id().value()
                + " preset="
                + settings.preset().name()
                + " period="
                + clock.label()
                + " clock="
                + clock.display());
        if (sides.swapped()) {
            sender.sendMessage("Ends: swapped at halftime");
        }
    }

    /**
     * Lists every loaded arena with its configured preset.
     *
     * @param sender command sender
     */
    void list(CommandSender sender) {
        List<LoadedArena> loaded = arenas.registry().loaded();
        if (loaded.isEmpty()) {
            sender.sendMessage("No arenas are loaded.");
            return;
        }
        sender.sendMessage("Rules presets:");
        for (LoadedArena arena : loaded) {
            sender.sendMessage("- " + arena.arena().id().value() + ": " + arena.arena().rulesPreset().name());
        }
    }

    /**
     * Forces a restart on an arena and prints the legal placement.
     *
     * @param sender command sender
     * @param arenaIdText arena id text
     * @param restartTypeText restart type text
     */
    void forceRestart(CommandSender sender, String arenaIdText, String restartTypeText) {
        RulesEngine engine = resolveEngine(sender, arenaIdText);
        if (engine == null) {
            return;
        }
        RestartType type = parseRestartType(restartTypeText);
        if (type == null) {
            sender.sendMessage("Unknown restart type. Use kickoff, throw_in, goal_kick, corner_kick, direct_free_kick, indirect_free_kick, or penalty_kick.");
            return;
        }
        RestartPlan plan = planFor(engine, type);
        Location location = toLocation(engine.arena(), plan.worldSpot(engine.arena()));
        sender.sendMessage("Forced restart: "
                + plan.type().name()
                + " for "
                + plan.takingTeam().name()
                + " | world "
                + format(location.getX())
                + ","
                + format(location.getY())
                + ","
                + format(location.getZ())
                + " | opponent distance "
                + format(plan.opponentPushDistanceMetres())
                + "m | cue "
                + plan.cue().label());
        plugin.getLogger().info("Forced restart arena="
                + engine.arena().id().value()
                + " type="
                + plan.type().name()
                + " team="
                + plan.takingTeam().name()
                + " spot="
                + format(location.getX())
                + ","
                + format(location.getY())
                + ","
                + format(location.getZ()));
        playCue(sender, plan.cue());
    }

    /**
     * Forces halftime side swap and prints the new end mapping and kickoff.
     *
     * @param sender command sender
     * @param arenaIdText arena id text
     */
    void forceHalftime(CommandSender sender, String arenaIdText) {
        RulesEngine engine = resolveEngine(sender, arenaIdText);
        if (engine == null) {
            return;
        }
        try {
            RestartPlan kickoff = engine.halftime();
            sender.sendMessage("Halftime applied on arena "
                    + engine.arena().id().value()
                    + ": Team A defends "
                    + engine.sides().defendingEnd(TeamSide.TEAM_A).name()
                    + ", Team B defends "
                    + engine.sides().defendingEnd(TeamSide.TEAM_B).name()
                    + ", kickoff "
                    + kickoff.takingTeam().name());
            plugin.getLogger().info("Forced halftime arena=" + engine.arena().id().value());
            playCue(sender, RefereeCue.HALFTIME);
        } catch (IllegalStateException exception) {
            sender.sendMessage("Halftime is only available in the first half.");
        }
    }

    /**
     * Starts the shootout period on an arena.
     *
     * @param sender command sender
     * @param arenaIdText arena id text
     */
    void forceShootout(CommandSender sender, String arenaIdText) {
        RulesEngine engine = resolveEngine(sender, arenaIdText);
        if (engine == null) {
            return;
        }
        engine.startShootout();
        sender.sendMessage("Shootout period started on arena "
                + engine.arena().id().value()
                + ": alternating Team A then Team B, five kicks each, then sudden death.");
        plugin.getLogger().info("Started shootout period arena=" + engine.arena().id().value());
        playCue(sender, RefereeCue.SHOOTOUT);
    }

    /**
     * Active rules engine for an arena, creating one on demand for admin
     * inspection when no match is running.
     *
     * @param arena arena
     * @return engine
     */
    private RulesEngine engineFor(Arena arena) {
        return engines.computeIfAbsent(arena.id(), key -> {
            RulesEngine engine = new RulesEngine(arena, RulesSettings.forPreset(arena.rulesPreset()));
            engine.startMatch();
            return engine;
        });
    }

    private RulesEngine resolveEngine(CommandSender sender, String arenaIdText) {
        ArenaId id;
        try {
            id = ArenaId.of(arenaIdText);
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(exception.getMessage());
            return null;
        }
        Optional<LoadedArena> loaded = arenas.registry().find(id);
        if (loaded.isEmpty()) {
            sender.sendMessage("Arena '" + arenaIdText + "' is not loaded.");
            return null;
        }
        return engineFor(loaded.get().arena());
    }

    private static RestartPlan planFor(RulesEngine engine, RestartType type) {
        Arena arena = engine.arena();
        RulesSettings settings = engine.settings();
        SideState sides = engine.sides();
        double halfLength = arena.pitch().halfLength();
        double halfWidth = arena.pitch().halfWidth();
        return switch (type) {
            case KICKOFF -> engine.startKickoff(engine.kickoffTeam());
            case THROW_IN -> engine.onOutOfPlay(
                            PlayOutcome.OUT_TOUCHLINE,
                            new PitchPoint(halfWidth + 0.2, 0.2, 12.0),
                            TeamSide.TEAM_A)
                    .orElseThrow();
            case GOAL_KICK -> {
                GoalEnd end = GoalEnd.NEGATIVE_Z;
                TeamSide defending = sides.defendingTeamAt(end);
                TeamSide lastTouch = RestartPlanner.opposite(defending);
                yield RestartPlanner.fromGoalLine(
                        arena,
                        end,
                        lastTouch,
                        new PitchPoint(2.0, 0.2, -halfLength - 0.3),
                        defending,
                        settings);
            }
            case CORNER_KICK -> {
                GoalEnd end = GoalEnd.NEGATIVE_Z;
                TeamSide defending = sides.defendingTeamAt(end);
                yield RestartPlanner.fromGoalLine(
                        arena,
                        end,
                        defending,
                        new PitchPoint(-halfWidth + 1.0, 0.2, -halfLength - 0.3),
                        defending,
                        settings);
            }
            case DIRECT_FREE_KICK -> RestartPlanner.freeKick(
                    arena, new PitchPoint(5.0, 0.0, 5.0), engine.kickoffTeam(), settings, false);
            case INDIRECT_FREE_KICK -> RestartPlanner.freeKick(
                    arena, new PitchPoint(5.0, 0.0, 5.0), RestartPlanner.opposite(engine.kickoffTeam()), settings, true);
            case PENALTY_KICK -> RestartPlanner.penalty(
                    arena, GoalEnd.NEGATIVE_Z, TeamSide.TEAM_B, settings);
        };
    }

    private static List<String> statusLines(RulesEngine engine) {
        RulesSettings settings = engine.settings();
        MatchClock clock = engine.clock();
        List<String> lines = new ArrayList<>();
        lines.add("Arena " + engine.arena().id().value() + " rules preset: " + settings.preset().name());
        lines.add("Halves: " + settings.halfSeconds() + "s, stoppage cap: " + settings.stoppageCapSeconds()
                + "s, halftime swap: " + settings.halftimeSwap());
        lines.add("Extra time: " + settings.extraTimeEnabled()
                + ", golden goal: " + settings.goldenGoalEnabled()
                + ", shootout: " + settings.shootoutEnabled());
        lines.add("Fouls: " + settings.foulsEnabled()
                + ", cards: " + settings.cardsEnabled()
                + ", opponent distance: " + format(settings.opponentPushDistanceMetres()) + "m"
                + ", quick restart delay: " + settings.quickRestartDelayTicks() + " ticks");
        lines.add("Clock: " + clock.label() + " " + clock.display()
                + ", kickoff team: " + engine.kickoffTeam().name()
                + ", Team A defends " + engine.sides().defendingEnd(TeamSide.TEAM_A).name()
                + ", Team B defends " + engine.sides().defendingEnd(TeamSide.TEAM_B).name());
        return lines;
    }

    /**
     * Parses a restart type name.
     *
     * @param raw raw text
     * @return type, or {@code null}
     */
    static RestartType parseRestartType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        for (RestartType type : RestartType.values()) {
            if (type.name().toLowerCase(Locale.ROOT).equals(normalized)) {
                return type;
            }
        }
        return null;
    }

    /**
     * Restart type names for command completion.
     *
     * @return lowercase names
     */
    static List<String> restartTypeNames() {
        List<String> names = new ArrayList<>();
        for (RestartType type : RestartType.values()) {
            names.add(type.name().toLowerCase(Locale.ROOT));
        }
        return names;
    }

    private void playCue(CommandSender sender, RefereeCue cue) {
        if (!(sender instanceof Player player)) {
            plugin.getLogger().info("Referee cue " + cue.label());
            return;
        }
        String soundKey = switch (cue) {
            case KICKOFF -> "block.note_block.pling";
            case RESTART -> "entity.experience_orb.pickup";
            case GOAL -> "entity.firework_rocket.twinkle";
            case FULL_TIME -> "block.anvil.land";
            case FOUL -> "ui.button.click";
            case HALFTIME -> "block.bell.use";
            case EXTRA_TIME -> "block.note_block.pling";
            case SHOOTOUT -> "block.note_block.bell";
        };
        scheduler.runOn(player, () -> player.playSound(player.getLocation(), soundKey, 1.0f, 1.0f));
    }

    private static Location toLocation(Arena arena, io.github.leogalli.velin.core.arena.ArenaPoint point) {
        org.bukkit.World world = org.bukkit.Bukkit.getWorld(arena.worldName());
        return new Location(world, point.x(), point.y(), point.z());
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
