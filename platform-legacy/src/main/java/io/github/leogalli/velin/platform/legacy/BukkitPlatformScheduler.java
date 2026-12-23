package io.github.leogalli.velin.platform.legacy;

import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.core.platform.ScheduledHandle;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Spigot-safe scheduler that runs every non-async task on the Bukkit main thread.
 *
 * <p>Location and entity arguments are accepted so callers keep the same
 * Folia-aware call sites. Spigot has no region ownership, so those tasks share
 * the main thread. Async tasks remain asynchronous and must not call Bukkit.
 */
public final class BukkitPlatformScheduler implements PlatformScheduler {

    private final Plugin plugin;
    private final Set<ScheduledHandle> handles = ConcurrentHashMap.newKeySet();

    /**
     * Creates a scheduler bound to {@code plugin}.
     *
     * @param plugin owning plugin
     */
    public BukkitPlatformScheduler(Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public void runGlobal(Runnable task) {
        runSync(task);
    }

    @Override
    public void runGlobalLater(Runnable task, long ticks) {
        track(plugin.getServer().getScheduler().runTaskLater(plugin, require(task), delay(ticks)));
    }

    @Override
    public ScheduledHandle runGlobalTimer(Runnable task, long delayTicks, long periodTicks) {
        return track(plugin.getServer()
                .getScheduler()
                .runTaskTimer(plugin, require(task), delay(delayTicks), period(periodTicks)));
    }

    @Override
    public void runAt(Location location, Runnable task) {
        Objects.requireNonNull(location, "location");
        runSync(task);
    }

    @Override
    public ScheduledHandle runAtTimer(Location location, Runnable task, long delayTicks, long periodTicks) {
        Objects.requireNonNull(location, "location");
        return runGlobalTimer(task, delayTicks, periodTicks);
    }

    @Override
    public void runOn(Entity entity, Runnable task) {
        Objects.requireNonNull(entity, "entity");
        runSync(task);
    }

    @Override
    public ScheduledHandle runOnTimer(Entity entity, Runnable task, long delayTicks, long periodTicks) {
        Objects.requireNonNull(entity, "entity");
        return runGlobalTimer(task, delayTicks, periodTicks);
    }

    @Override
    public void runAsync(Runnable task) {
        track(plugin.getServer().getScheduler().runTaskAsynchronously(plugin, require(task)));
    }

    @Override
    public ScheduledHandle runAsyncTimer(Runnable task, long delayTicks, long periodTicks) {
        return track(plugin.getServer()
                .getScheduler()
                .runTaskTimerAsynchronously(plugin, require(task), delay(delayTicks), period(periodTicks)));
    }

    @Override
    public void cancelAll() {
        for (ScheduledHandle handle : handles) {
            handle.cancel();
        }
        handles.clear();
        plugin.getServer().getScheduler().cancelTasks(plugin);
    }

    private void runSync(Runnable task) {
        Runnable work = require(task);
        if (Bukkit.isPrimaryThread()) {
            work.run();
            return;
        }
        track(plugin.getServer().getScheduler().runTask(plugin, work));
    }

    private ScheduledHandle track(BukkitTask task) {
        BukkitHandle handle = new BukkitHandle(task);
        handles.add(handle);
        return handle;
    }

    private static long delay(long ticks) {
        if (ticks < 0L) {
            throw new IllegalArgumentException("ticks must be non-negative");
        }
        return ticks;
    }

    private static long period(long ticks) {
        if (ticks < 1L) {
            throw new IllegalArgumentException("periodTicks must be at least 1");
        }
        return ticks;
    }

    private static Runnable require(Runnable task) {
        return Objects.requireNonNull(task, "task");
    }

    private static final class BukkitHandle implements ScheduledHandle {

        private final BukkitTask task;

        private BukkitHandle(BukkitTask task) {
            this.task = task;
        }

        @Override
        public void cancel() {
            task.cancel();
        }

        @Override
        public boolean cancelled() {
            return task.isCancelled();
        }
    }
}
