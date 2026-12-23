package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaPoint;
import io.github.leogalli.velin.core.arena.ArenaWorldAccess;
import io.github.leogalli.velin.core.arena.GoalEnd;
import io.github.leogalli.velin.core.arena.GoalSpec;
import io.github.leogalli.velin.core.arena.LocalFrame;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.BoundingBox;

/**
 * Bukkit world access for arena sampling, snapshot restore, and entity cleanup.
 *
 * <p>The playing-surface plane is the top face of the highest motion-blocking
 * block, which matches the Y where a football rests.
 */
public final class BukkitArenaWorldAccess implements ArenaWorldAccess {

    private static final double PADDING_M = 4.0;

    /**
     * Creates world access.
     */
    public BukkitArenaWorldAccess() {
    }

    @Override
    public boolean isWorldLoaded(String worldName) {
        return Bukkit.getWorld(worldName) != null;
    }

    @Override
    public double surfacePlaneY(String worldName, double x, double z) {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return Double.NaN;
        }
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        return world.getHighestBlockYAt(blockX, blockZ) + 1.0;
    }

    @Override
    public int removeMatchEntities(Arena arena) {
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return 0;
        }
        BoundingBox box = bounds(arena);
        int removed = 0;
        for (Entity entity : world.getNearbyEntities(box)) {
            if (shouldRemove(entity)) {
                entity.remove();
                removed++;
            }
        }
        return removed;
    }

    @Override
    public void captureSnapshot(Arena arena, Path file) {
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return;
        }
        BoundingBox box = bounds(arena);
        try {
            Files.createDirectories(file.getParent());
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    new GZIPOutputStream(Files.newOutputStream(file)), StandardCharsets.UTF_8))) {
                int minX = (int) Math.floor(box.getMinX());
                int minY = (int) Math.floor(box.getMinY());
                int minZ = (int) Math.floor(box.getMinZ());
                int maxX = (int) Math.floor(box.getMaxX());
                int maxY = (int) Math.floor(box.getMaxY());
                int maxZ = (int) Math.floor(box.getMaxZ());
                for (int x = minX; x <= maxX; x++) {
                    for (int y = minY; y <= maxY; y++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            Block block = world.getBlockAt(x, y, z);
                            writer.write(x + " " + y + " " + z + " " + block.getBlockData().getAsString());
                            writer.newLine();
                        }
                    }
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot capture arena snapshot for " + arena.id().value(), exception);
        }
    }

    @Override
    public void restoreSnapshot(Arena arena, Path file) {
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null || !Files.isRegularFile(file)) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(" ", 4);
                if (parts.length != 4) {
                    continue;
                }
                int x = Integer.parseInt(parts[0]);
                int y = Integer.parseInt(parts[1]);
                int z = Integer.parseInt(parts[2]);
                world.getBlockAt(x, y, z).setBlockData(Bukkit.createBlockData(parts[3]), false);
            }
        } catch (IOException | IllegalArgumentException exception) {
            throw new IllegalStateException("Cannot restore arena snapshot for " + arena.id().value(), exception);
        }
    }

    /**
     * Sample locations covering the pitch centre, corners, and axis midpoints.
     *
     * @param arena arena
     * @return world locations on the stored surface plane
     */
    public List<Location> sampleLocations(Arena arena) {
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return List.of();
        }
        LocalFrame frame = new LocalFrame(arena.pitch());
        double[] xs = {-arena.pitch().halfWidth(), 0.0, arena.pitch().halfWidth()};
        double[] zs = {-arena.pitch().halfLength(), 0.0, arena.pitch().halfLength()};
        List<Location> locations = new ArrayList<>();
        for (double x : xs) {
            for (double z : zs) {
                ArenaPoint point = frame.toWorld(new ArenaPoint(x, 0.0, z));
                locations.add(new Location(world, point.x(), arena.pitch().surfaceY(), point.z()));
            }
        }
        return locations;
    }

    /**
     * Centre location used to own arena region work.
     *
     * @param arena arena
     * @return centre location, or {@code null} when the world is missing
     */
    public Location centreLocation(Arena arena) {
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            return null;
        }
        return new Location(world, arena.pitch().centre().x(), arena.pitch().surfaceY(), arena.pitch().centre().z());
    }

    private static boolean shouldRemove(Entity entity) {
        return entity instanceof ItemDisplay
                || entity instanceof Interaction
                || entity instanceof Item
                || (entity instanceof ArmorStand stand && stand.customName() != null);
    }

    private static BoundingBox bounds(Arena arena) {
        LocalFrame frame = new LocalFrame(arena.pitch());
        double extra = PADDING_M + maxDepth(arena);
        ArenaPoint min = frame.toWorld(new ArenaPoint(
                -arena.pitch().halfWidth() - extra, -8.0, -arena.pitch().halfLength() - extra));
        ArenaPoint max = frame.toWorld(new ArenaPoint(
                arena.pitch().halfWidth() + extra, 16.0, arena.pitch().halfLength() + extra));
        return new BoundingBox(
                Math.min(min.x(), max.x()),
                arena.pitch().surfaceY() - 8.0,
                Math.min(min.z(), max.z()),
                Math.max(min.x(), max.x()),
                arena.pitch().surfaceY() + 16.0,
                Math.max(min.z(), max.z()));
    }

    private static double maxDepth(Arena arena) {
        double depth = 0.0;
        for (GoalEnd end : GoalEnd.values()) {
            GoalSpec goal = arena.goal(end);
            depth = Math.max(depth, goal.depthMetres());
        }
        return depth;
    }
}
