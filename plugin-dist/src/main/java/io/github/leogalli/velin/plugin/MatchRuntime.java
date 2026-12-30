package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.event.MatchEndEvent;
import io.github.leogalli.velin.api.event.MatchStartEvent;
import io.github.leogalli.velin.api.match.MatchEndReason;
import io.github.leogalli.velin.api.match.MatchService;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import io.github.leogalli.velin.api.match.RosterSlot;
import io.github.leogalli.velin.api.match.TeamSide;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaPoint;
import io.github.leogalli.velin.core.arena.ArenaPose;
import io.github.leogalli.velin.core.arena.AxisBox;
import io.github.leogalli.velin.core.arena.LoadedArena;
import io.github.leogalli.velin.core.match.ArenaMatch;
import io.github.leogalli.velin.core.match.ArenaMatchEntities;
import io.github.leogalli.velin.core.match.InMemoryRatings;
import io.github.leogalli.velin.core.match.MatchActionResult;
import io.github.leogalli.velin.core.match.MatchArenaView;
import io.github.leogalli.velin.core.match.MatchCoordinator;
import io.github.leogalli.velin.core.match.MatchEventSink;
import io.github.leogalli.velin.core.match.PartyManager;
import io.github.leogalli.velin.core.platform.BallRenderer;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.core.platform.ScheduledHandle;
import io.github.leogalli.velin.physics.PhysicsConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/**
 * Bukkit-facing match runtime: ticks matchmaking, fires lifecycle events, owns
 * isolated per-arena match balls, and moves players between arenas and spawns.
 */
final class MatchRuntime implements MatchEventSink, Listener {

    private final Plugin plugin;
    private final PlatformScheduler scheduler;
    private final ArenaRuntime arenas;
    private final ArenaMatchEntities entities;
    private final MatchCoordinator coordinator;
    private final RulesRuntime rules;
    private final Map<UUID, ScheduledHandle> spectatorTickers = new ConcurrentHashMap<>();
    private ScheduledHandle ticker;

    MatchRuntime(
            Plugin plugin,
            PlatformScheduler scheduler,
            ArenaRuntime arenas,
            BallRenderer renderer,
            RulesRuntime rules) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.arenas = Objects.requireNonNull(arenas, "arenas");
        this.entities = new ArenaMatchEntities(Objects.requireNonNull(renderer, "renderer"));
        this.rules = Objects.requireNonNull(rules, "rules");
        this.coordinator = new MatchCoordinator(this::arenaViews, this, new InMemoryRatings(), new PartyManager());
    }

    /**
     * Registers listeners and starts the lifecycle timer.
     */
    void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        ticker = scheduler.runGlobalTimer(() -> {
            coordinator.tick();
            for (MatchSnapshot snapshot : coordinator.matches()) {
                rules.tickMatch(snapshot.arenaId(), snapshot.phase());
            }
        }, 1L, 1L);
        plugin.getLogger().info("Registered match lifecycle timer and listeners");
    }

    /**
     * Ends every match, removes match balls, and unregisters listeners.
     */
    void shutdown() {
        if (ticker != null) {
            ticker.cancel();
        }
        coordinator.shutdown(MatchEndReason.DISABLE);
        HandlerList.unregisterAll(this);
        entities.removeAll();
        stopAllSpectatorBounds();
        plugin.getLogger().info("Ended all matches and removed match ball displays");
    }

    /**
     * Match coordinator.
     *
     * @return coordinator
     */
    MatchCoordinator coordinator() {
        return coordinator;
    }

    /**
     * Public match service backed by the coordinator.
     *
     * @return service
     */
    MatchService service() {
        return coordinator.service();
    }

    /**
     * Moves a player into their attached arena lobby, team spawn, or spectator
     * viewpoint after a successful join, queue start, or reconnect.
     *
     * @param player player
     * @param arenaId arena id
     */
    void teleportAfterAttach(Player player, ArenaId arenaId) {
        Objects.requireNonNull(player, "player");
        Optional<ArenaMatch> match = coordinator.activeMatch(arenaId);
        if (match.isEmpty()) {
            return;
        }
        UUID playerId = player.getUniqueId();
        if (match.get().spectators().contains(playerId)) {
            teleportSpectator(player, arenaId);
            return;
        }
        Optional<TeamSide> side = match.get().teamOf(playerId);
        Optional<RosterSlot> slot = match.get().slotOf(playerId);
        if (side.isPresent() && slot.isPresent()) {
            Location target = teamSpawn(arenaId, side.get(), slot.get().role(), 0);
            scheduler.runOn(player, () -> {
                player.setAllowFlight(false);
                player.setFlying(false);
                player.teleport(target);
            });
        }
    }

    /**
     * Moves a spectator into the arena spectator viewpoint with flight enabled.
     *
     * @param player player
     * @param arenaId arena id
     */
    void teleportSpectator(Player player, ArenaId arenaId) {
        Objects.requireNonNull(player, "player");
        Optional<Location> target = spectatorLocation(arenaId);
        if (target.isEmpty()) {
            return;
        }
        Location location = target.get();
        UUID playerId = player.getUniqueId();
        scheduler.runOn(player, () -> {
            player.setAllowFlight(true);
            player.setFlying(true);
            player.teleport(location);
            startSpectatorBounds(playerId, arenaId);
        });
    }

    /**
     * Stops spectator bounds clamping for a player.
     *
     * @param playerId player id
     */
    void stopSpectating(UUID playerId) {
        ScheduledHandle handle = spectatorTickers.remove(Objects.requireNonNull(playerId, "playerId"));
        if (handle != null) {
            handle.cancel();
        }
    }

    /**
     * Returns a player to their current world spawn and clears flight.
     *
     * @param player player
     */
    void sendToWorldSpawn(Player player) {
        Objects.requireNonNull(player, "player");
        stopSpectating(player.getUniqueId());
        Location spawn = player.getWorld().getSpawnLocation().clone();
        scheduler.runOn(player, () -> {
            player.setAllowFlight(false);
            player.setFlying(false);
            player.teleport(spawn);
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!coordinator.isReserved(player.getUniqueId())) {
            return;
        }
        MatchActionResult result = coordinator.reconnect(player.getUniqueId());
        if (!result.accepted()) {
            return;
        }
        Optional<MatchSnapshot> snapshot = coordinator.matchByPlayer(player.getUniqueId());
        if (snapshot.isPresent()) {
            plugin.getLogger().info("Reconnected " + player.getName() + " to arena " + snapshot.get().arenaId().value());
            teleportAfterAttach(player, snapshot.get().arenaId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        stopSpectating(event.getPlayer().getUniqueId());
        coordinator.disconnect(event.getPlayer().getUniqueId());
    }

    @Override
    public boolean onMatchStart(ArenaMatch match, MatchSnapshot snapshot) {
        MatchStartEvent event = new MatchStartEvent(snapshot);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            plugin.getLogger().info("Match start cancelled on arena " + match.arenaId().value());
            return false;
        }
        plugin.getLogger().info("Match started on arena " + match.arenaId().value());
        rules.onMatchStart(match);
        startMatchBall(match);
        teleportParticipants(match);
        return true;
    }

    @Override
    public void onMatchEnd(ArenaMatch match, MatchSnapshot snapshot, MatchEndReason reason) {
        Bukkit.getPluginManager().callEvent(new MatchEndEvent(snapshot, reason));
        rules.onMatchEnd(match.arenaId());
        removeMatchBall(match);
        plugin.getLogger().info("Match ended on arena " + match.arenaId().value() + " reason=" + reason.name());
        Optional<Location> arenaTarget = reason == MatchEndReason.DISABLE
                ? Optional.empty()
                : lobbyLocation(match.arenaId());
        for (UUID playerId : match.attachedPlayerIds()) {
            stopSpectating(playerId);
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                continue;
            }
            Location target = arenaTarget.orElseGet(() -> player.getWorld().getSpawnLocation().clone());
            scheduler.runOn(player, () -> {
                player.setAllowFlight(false);
                player.setFlying(false);
                player.teleport(target);
            });
        }
    }

    private void startSpectatorBounds(UUID playerId, ArenaId arenaId) {
        stopSpectating(playerId);
        LoadedArena loaded = arenas.registry().find(arenaId).orElse(null);
        if (loaded == null || loaded.arena().spectatorBounds().inverted()) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return;
        }
        ScheduledHandle handle = scheduler.runOnTimer(player, () -> clampSpectator(playerId, arenaId), 2L, 2L);
        spectatorTickers.put(playerId, handle);
    }

    private void clampSpectator(UUID playerId, ArenaId arenaId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) {
            stopSpectating(playerId);
            return;
        }
        LoadedArena loaded = arenas.registry().find(arenaId).orElse(null);
        if (loaded == null) {
            stopSpectating(playerId);
            return;
        }
        Arena arena = loaded.arena();
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null || !player.getWorld().equals(world)) {
            return;
        }
        AxisBox bounds = arena.spectatorBounds().ordered();
        Location location = player.getLocation();
        ArenaPoint point = new ArenaPoint(location.getX(), location.getY(), location.getZ());
        if (bounds.contains(point, 0.0)) {
            return;
        }
        double x = Math.max(bounds.min().x(), Math.min(bounds.max().x(), location.getX()));
        double y = Math.max(bounds.min().y(), Math.min(bounds.max().y(), location.getY()));
        double z = Math.max(bounds.min().z(), Math.min(bounds.max().z(), location.getZ()));
        Location clamped = new Location(world, x, y, z, location.getYaw(), location.getPitch());
        player.teleport(clamped);
        player.setVelocity(new org.bukkit.util.Vector(0.0, 0.0, 0.0));
    }

    private void stopAllSpectatorBounds() {
        for (UUID playerId : Map.copyOf(spectatorTickers).keySet()) {
            stopSpectating(playerId);
        }
    }

    private List<MatchArenaView> arenaViews() {
        List<MatchArenaView> views = new ArrayList<>();
        for (LoadedArena loaded : arenas.registry().loaded()) {
            Arena arena = loaded.arena();
            views.add(new MatchArenaView(
                    arena.id(),
                    loaded.enabled(),
                    loaded.validation().valid(),
                    arena.formats(),
                    arena.rulesPreset(),
                    arena.maxSpectators()));
        }
        return views;
    }

    private void startMatchBall(ArenaMatch match) {
        LoadedArena loaded = arenas.registry().find(match.arenaId()).orElse(null);
        if (loaded == null) {
            return;
        }
        Arena arena = loaded.arena();
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return;
        }
        Location centre = new Location(
                world,
                arena.pitch().centre().x(),
                arena.pitch().surfaceY() + PhysicsConstants.RADIUS_M,
                arena.pitch().centre().z());
        scheduler.runAt(centre, () -> entities.spawn(
                match.arenaId(), centre.clone(), ArenaMatchEntities.restingSnapshot(arena.surface())));
    }

    private void removeMatchBall(ArenaMatch match) {
        Optional<Location> location = pitchCentre(match.arenaId());
        if (location.isPresent()) {
            scheduler.runAt(location.get(), () -> entities.remove(match.arenaId()));
        } else {
            scheduler.runGlobal(() -> entities.remove(match.arenaId()));
        }
    }

    private void teleportParticipants(ArenaMatch match) {
        LoadedArena loaded = arenas.registry().find(match.arenaId()).orElse(null);
        if (loaded == null) {
            return;
        }
        for (TeamSide side : new TeamSide[] {TeamSide.TEAM_A, TeamSide.TEAM_B}) {
            List<RosterSlot> roster = match.roster(side);
            for (int index = 0; index < roster.size(); index++) {
                RosterSlot slot = roster.get(index);
                Player player = Bukkit.getPlayer(slot.playerId());
                if (player == null || !player.isOnline()) {
                    continue;
                }
                Location target = teamSpawn(match.arenaId(), side, slot.role(), index);
                scheduler.runOn(player, () -> {
                    player.setAllowFlight(false);
                    player.setFlying(false);
                    player.teleport(target);
                });
            }
        }
    }

    private Location teamSpawn(ArenaId arenaId, TeamSide side, io.github.leogalli.velin.api.match.TacticalRole role, int index) {
        LoadedArena loaded = arenas.registry().find(arenaId).orElse(null);
        if (loaded == null) {
            return fallbackSpawn();
        }
        Arena arena = loaded.arena();
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return fallbackSpawn();
        }
        boolean teamASide = side == TeamSide.TEAM_A;
        Map<Integer, ArenaPose> roleSlots = arena.spawns().team(teamASide).get(role);
        ArenaPose pose = selectPose(roleSlots, index);
        if (pose == null) {
            pose = selectPose(arena.spawns().generic(teamASide), index);
        }
        if (pose == null) {
            pose = arena.spawns().lobby();
        }
        return poseLocation(world, pose);
    }

    private Optional<Location> lobbyLocation(ArenaId arenaId) {
        LoadedArena loaded = arenas.registry().find(arenaId).orElse(null);
        if (loaded == null) {
            return Optional.empty();
        }
        Arena arena = loaded.arena();
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return Optional.empty();
        }
        return Optional.of(poseLocation(world, arena.spawns().lobby()));
    }

    private Optional<Location> spectatorLocation(ArenaId arenaId) {
        LoadedArena loaded = arenas.registry().find(arenaId).orElse(null);
        if (loaded == null) {
            return Optional.empty();
        }
        Arena arena = loaded.arena();
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return Optional.empty();
        }
        if (!arena.spawns().spectator().isEmpty()) {
            return Optional.of(poseLocation(world, arena.spawns().spectator().getFirst()));
        }
        return Optional.of(poseLocation(world, arena.spawns().lobby()));
    }

    private Optional<Location> pitchCentre(ArenaId arenaId) {
        LoadedArena loaded = arenas.registry().find(arenaId).orElse(null);
        if (loaded == null) {
            return Optional.empty();
        }
        Arena arena = loaded.arena();
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return Optional.empty();
        }
        return Optional.of(new Location(
                world,
                arena.pitch().centre().x(),
                arena.pitch().surfaceY() + PhysicsConstants.RADIUS_M,
                arena.pitch().centre().z()));
    }

    private static ArenaPose selectPose(Map<Integer, ArenaPose> slots, int index) {
        if (slots == null || slots.isEmpty()) {
            return null;
        }
        ArenaPose pose = slots.get(index);
        if (pose != null) {
            return pose;
        }
        return slots.get(slots.keySet().stream().min(Integer::compareTo).orElse(0));
    }

    private Location fallbackSpawn() {
        World world = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().getFirst();
        if (world == null) {
            throw new IllegalStateException("No world is loaded");
        }
        return world.getSpawnLocation().clone();
    }

    private static Location poseLocation(World world, ArenaPose pose) {
        return new Location(
                world,
                pose.point().x(),
                pose.point().y(),
                pose.point().z(),
                (float) pose.yawDegrees(),
                (float) pose.pitchDegrees());
    }
}
