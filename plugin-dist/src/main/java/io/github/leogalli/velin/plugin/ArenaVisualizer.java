package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.core.arena.ArenaDraft;
import io.github.leogalli.velin.core.arena.ArenaPoint;
import io.github.leogalli.velin.core.arena.GoalEnd;
import io.github.leogalli.velin.core.arena.GoalSpec;
import io.github.leogalli.velin.core.arena.LocalFrame;
import io.github.leogalli.velin.core.arena.PitchSpec;
import io.github.leogalli.velin.core.arena.VisualLayer;
import io.github.leogalli.velin.core.arena.VisualMarker;
import io.github.leogalli.velin.core.arena.VisualSegment;
import io.github.leogalli.velin.core.arena.VisualizerGeometry;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.core.platform.ScheduledHandle;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Per-admin setup visualizer. Particles go only to the editing player.
 * Display markers are hidden by default and shown only to that admin.
 *
 * <p>Entities are non-persistent and invulnerable. Particle ticks run on the
 * editor's entity scheduler because they send packets only to that player.
 * Entity spawn and removal run on the owning region or entity scheduler.
 */
final class ArenaVisualizer {

    private static final double STEP_M = 0.75;

    private final Plugin plugin;
    private final PlatformScheduler scheduler;
    private final Map<UUID, LiveVisual> live = new ConcurrentHashMap<>();

    ArenaVisualizer(Plugin plugin, PlatformScheduler scheduler) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    void show(Player player, ArenaDraft draft, VisualLayer layer) {
        stop(player.getUniqueId());
        LiveVisual visual = new LiveVisual(draft, layer);
        live.put(player.getUniqueId(), visual);
        spawnMarkers(player, visual.draft, layer, visual);
        visual.particles = scheduler.runOnTimer(player, () -> drawParticles(player, visual), 1L, 10L);
    }

    void stop(UUID playerId) {
        LiveVisual visual = live.remove(playerId);
        if (visual == null) {
            return;
        }
        if (visual.particles != null) {
            visual.particles.cancel();
        }
        for (Entity entity : visual.entities) {
            remove(entity);
        }
        visual.entities.clear();
    }

    void stopWorld(String worldName) {
        for (Map.Entry<UUID, LiveVisual> entry : live.entrySet()) {
            if (worldName.equals(entry.getValue().draft.worldName())) {
                stop(entry.getKey());
            }
        }
    }

    void stopAll() {
        for (UUID playerId : List.copyOf(live.keySet())) {
            stop(playerId);
        }
    }

    int liveEntityCount() {
        int count = 0;
        for (LiveVisual visual : live.values()) {
            for (Entity entity : visual.entities) {
                if (entity.isValid()) {
                    count++;
                }
            }
        }
        return count;
    }

    private void spawnMarkers(Player player, ArenaDraft draft, VisualLayer layer, LiveVisual visual) {
        World world = Bukkit.getWorld(draft.worldName());
        if (world == null) {
            return;
        }
        for (VisualMarker marker : VisualizerGeometry.markers(draft, layer)) {
            Location location = location(world, marker.point());
            scheduler.runAt(location, () -> spawnLabel(player, location, marker.label(), visual));
        }
        if (layer == VisualLayer.ALL || layer == VisualLayer.GOALS) {
            draft.pitch().ifPresent(pitch -> {
                draft.negativeZGoal()
                        .ifPresent(goal -> spawnGoalDisplays(player, world, pitch, goal, GoalEnd.NEGATIVE_Z, visual));
                draft.positiveZGoal()
                        .ifPresent(goal -> spawnGoalDisplays(player, world, pitch, goal, GoalEnd.POSITIVE_Z, visual));
            });
        }
    }

    private void spawnGoalDisplays(
            Player player, World world, PitchSpec pitch, GoalSpec goal, GoalEnd end, LiveVisual visual) {
        LocalFrame frame = new LocalFrame(pitch);
        ArenaPoint local = frame.toLocal(goal.centre());
        double half = goal.halfWidth() + goal.postRadiusMetres();
        double line = frame.goalLineZ(end);
        double back = line + frame.outwardSign(end) * goal.depthMetres();
        float yaw = (float) pitch.yawDegrees();
        spawnBlock(
                player,
                location(world, raise(frame.toWorld(new ArenaPoint(local.x() - half, 0.0, line)), goal.heightMetres() * 0.5)),
                Material.YELLOW_CONCRETE,
                0.12f,
                (float) goal.heightMetres(),
                0.12f,
                yaw,
                visual);
        spawnBlock(
                player,
                location(world, raise(frame.toWorld(new ArenaPoint(local.x() + half, 0.0, line)), goal.heightMetres() * 0.5)),
                Material.ORANGE_CONCRETE,
                0.12f,
                (float) goal.heightMetres(),
                0.12f,
                yaw,
                visual);
        ArenaPoint leftTop = raise(frame.toWorld(new ArenaPoint(local.x() - half, 0.0, line)), goal.heightMetres());
        ArenaPoint rightTop = raise(frame.toWorld(new ArenaPoint(local.x() + half, 0.0, line)), goal.heightMetres());
        spawnBlock(
                player,
                location(world, midpoint(leftTop, rightTop)),
                Material.WHITE_CONCRETE,
                (float) (half * 2.0),
                0.12f,
                0.12f,
                yaw,
                visual);
        spawnBlock(
                player,
                location(world, raise(frame.toWorld(new ArenaPoint(local.x(), 0.0, back)), goal.heightMetres() * 0.5)),
                Material.LIME_CONCRETE,
                (float) (half * 2.0),
                (float) goal.heightMetres(),
                0.04f,
                yaw,
                visual);
        spawnBlock(
                player,
                location(
                        world,
                        raise(
                                frame.toWorld(new ArenaPoint(local.x() - half, 0.0, (line + back) * 0.5)),
                                goal.heightMetres() * 0.5)),
                Material.CYAN_CONCRETE,
                0.04f,
                (float) goal.heightMetres(),
                (float) goal.depthMetres(),
                yaw,
                visual);
        spawnBlock(
                player,
                location(
                        world,
                        raise(
                                frame.toWorld(new ArenaPoint(local.x() + half, 0.0, (line + back) * 0.5)),
                                goal.heightMetres() * 0.5)),
                Material.LIGHT_BLUE_CONCRETE,
                0.04f,
                (float) goal.heightMetres(),
                (float) goal.depthMetres(),
                yaw,
                visual);
    }

    private void spawnBlock(
            Player player,
            Location location,
            Material material,
            float scaleX,
            float scaleY,
            float scaleZ,
            float yawDegrees,
            LiveVisual visual) {
        scheduler.runAt(location, () -> {
            if (!displaysPresent()) {
                return;
            }
            BlockDisplay display = location.getWorld().spawn(location, BlockDisplay.class, entity -> {
                entity.setPersistent(false);
                entity.setInvulnerable(true);
                entity.setGravity(false);
                entity.setVisibleByDefault(false);
                entity.setBlock(material.createBlockData());
                entity.setBrightness(new Display.Brightness(15, 15));
                entity.setTransformation(new Transformation(
                        new Vector3f(-scaleX * 0.5f, -scaleY * 0.5f, -scaleZ * 0.5f),
                        new Quaternionf().rotateY((float) Math.toRadians(yawDegrees)),
                        new Vector3f(scaleX, scaleY, scaleZ),
                        new Quaternionf()));
            });
            visual.entities.add(display);
            scheduler.runOn(player, () -> {
                if (player.isOnline()) {
                    player.showEntity(plugin, display);
                }
            });
        });
    }

    private void spawnLabel(Player player, Location location, String label, LiveVisual visual) {
        Entity entity;
        if (textDisplayPresent()) {
            TextDisplay display = location.getWorld().spawn(location.clone().add(0.0, 1.2, 0.0), TextDisplay.class, spawned -> {
                spawned.setPersistent(false);
                spawned.setInvulnerable(true);
                spawned.setGravity(false);
                spawned.setVisibleByDefault(false);
                spawned.setBillboard(Display.Billboard.CENTER);
                PaperPlainText.textDisplay(spawned, label);
            });
            entity = display;
        } else {
            ArmorStand stand = location.getWorld().spawn(location, ArmorStand.class, spawned -> {
                spawned.setPersistent(false);
                spawned.setInvulnerable(true);
                spawned.setGravity(false);
                spawned.setVisible(false);
                spawned.setMarker(true);
                spawned.setVisibleByDefault(false);
                PaperPlainText.entityName(spawned, label);
                spawned.setCustomNameVisible(true);
            });
            entity = stand;
        }
        visual.entities.add(entity);
        scheduler.runOn(player, () -> {
            if (player.isOnline()) {
                player.showEntity(plugin, entity);
            }
        });
    }

    private void drawParticles(Player player, LiveVisual visual) {
        if (!player.isOnline()) {
            return;
        }
        World world = Bukkit.getWorld(visual.draft.worldName());
        if (world == null || !player.getWorld().equals(world)) {
            return;
        }
        for (VisualSegment segment : VisualizerGeometry.segments(visual.draft, visual.layer)) {
            Particle.DustOptions dust = new Particle.DustOptions(color(segment.palette()), 1.0f);
            ArenaPoint start = segment.start();
            ArenaPoint end = segment.end();
            double length = Math.hypot(Math.hypot(end.x() - start.x(), end.y() - start.y()), end.z() - start.z());
            int samples = Math.max(1, (int) Math.ceil(length / STEP_M));
            for (int i = 0; i <= samples; i++) {
                double t = (double) i / (double) samples;
                player.spawnParticle(
                        Particle.DUST,
                        start.x() + (end.x() - start.x()) * t,
                        start.y() + 0.05 + (end.y() - start.y()) * t,
                        start.z() + (end.z() - start.z()) * t,
                        1,
                        0.0,
                        0.0,
                        0.0,
                        0.0,
                        dust);
            }
        }
    }

    private void remove(Entity entity) {
        if (entity == null || !entity.isValid()) {
            return;
        }
        if (Bukkit.isOwnedByCurrentRegion(entity)) {
            entity.remove();
            return;
        }
        scheduler.runOn(entity, () -> {
            if (entity.isValid()) {
                entity.remove();
            }
        });
    }

    private static boolean displaysPresent() {
        try {
            Class.forName("org.bukkit.entity.BlockDisplay");
            return true;
        } catch (ClassNotFoundException exception) {
            return false;
        }
    }

    private static boolean textDisplayPresent() {
        try {
            Class.forName("org.bukkit.entity.TextDisplay");
            return true;
        } catch (ClassNotFoundException exception) {
            return false;
        }
    }

    private static Location location(World world, ArenaPoint point) {
        return new Location(world, point.x(), point.y(), point.z());
    }

    private static ArenaPoint raise(ArenaPoint point, double height) {
        return new ArenaPoint(point.x(), point.y() + height, point.z());
    }

    private static ArenaPoint midpoint(ArenaPoint first, ArenaPoint second) {
        return new ArenaPoint(
                (first.x() + second.x()) * 0.5, (first.y() + second.y()) * 0.5, (first.z() + second.z()) * 0.5);
    }

    private static Color color(String palette) {
        return switch (palette) {
            case "left_post" -> Color.YELLOW;
            case "right_post" -> Color.ORANGE;
            case "crossbar" -> Color.WHITE;
            case "net_back" -> Color.LIME;
            case "net_side" -> Color.AQUA;
            case "penalty" -> Color.RED;
            case "goal_area" -> Color.FUCHSIA;
            case "centre", "halfway" -> Color.SILVER;
            case "corner" -> Color.OLIVE;
            case "touchline" -> Color.WHITE;
            default -> Color.WHITE;
        };
    }

    private static final class LiveVisual {
        private final List<Entity> entities = new CopyOnWriteArrayList<>();
        private final ArenaDraft draft;
        private final VisualLayer layer;
        private ScheduledHandle particles;

        private LiveVisual(ArenaDraft draft, VisualLayer layer) {
            this.draft = draft;
            this.layer = layer;
        }
    }
}
