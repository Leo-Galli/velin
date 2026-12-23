package io.github.leogalli.velin.platform.paper;

import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.core.platform.ScheduledHandle;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Paper and Folia scheduler backed by the regionized Paper schedulers.
 *
 * <p>This class never calls {@code BukkitScheduler}. Global work uses
 * {@code GlobalRegionScheduler}, location work uses {@code RegionScheduler},
 * entity work uses {@code EntityScheduler}, and async work uses {@code AsyncScheduler}.
 */
public final class PaperPlatformScheduler implements PlatformScheduler {

    private static final long TICK_MILLIS = 50L;

    private final Plugin plugin;
    private final Set<ScheduledHandle> handles = ConcurrentHashMap.newKeySet();

    /**
     * Creates a scheduler bound to {@code plugin}.
     *
     * @param plugin owning plugin
     */
    public PaperPlatformScheduler(Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public void runGlobal(Runnable task) {
        plugin.getServer().getGlobalRegionScheduler().execute(plugin, require(task));
    }

    @Override
    public void runGlobalLater(Runnable task, long ticks) {
        track(plugin.getServer().getGlobalRegionScheduler().runDelayed(plugin, consumer(task), delay(ticks)));
    }

    @Override
    public ScheduledHandle runGlobalTimer(Runnable task, long delayTicks, long periodTicks) {
        return track(plugin.getServer()
                .getGlobalRegionScheduler()
                .runAtFixedRate(plugin, consumer(task), delay(delayTicks), period(periodTicks)));
    }

    @Override
    public void runAt(Location location, Runnable task) {
        plugin.getServer().getRegionScheduler().execute(plugin, require(location), require(task));
    }

    @Override
    public ScheduledHandle runAtTimer(Location location, Runnable task, long delayTicks, long periodTicks) {
        return track(plugin.getServer()
                .getRegionScheduler()
                .runAtFixedRate(
                        plugin, require(location), consumer(task), delay(delayTicks), period(periodTicks)));
    }

    @Override
    public void runOn(Entity entity, Runnable task) {
        Entity target = require(entity);
        Runnable work = require(task);
        if (Bukkit.isOwnedByCurrentRegion(target)) {
            work.run();
            return;
        }
        target.getScheduler().execute(plugin, work, null, 1L);
    }

    @Override
    public ScheduledHandle runOnTimer(Entity entity, Runnable task, long delayTicks, long periodTicks) {
        ScheduledTask scheduled = require(entity)
                .getScheduler()
                .runAtFixedRate(plugin, consumer(task), null, delay(delayTicks), period(periodTicks));
        if (scheduled == null) {
            return CancelledHandle.INSTANCE;
        }
        return track(scheduled);
    }

    @Override
    public void runAsync(Runnable task) {
        track(plugin.getServer().getAsyncScheduler().runNow(plugin, consumer(task)));
    }

    @Override
    public ScheduledHandle runAsyncTimer(Runnable task, long delayTicks, long periodTicks) {
        return track(plugin.getServer()
                .getAsyncScheduler()
                .runAtFixedRate(
                        plugin,
                        consumer(task),
                        ticksToMillis(delayTicks),
                        ticksToMillis(period(periodTicks)),
                        TimeUnit.MILLISECONDS));
    }

    @Override
    public void cancelAll() {
        for (ScheduledHandle handle : handles) {
            handle.cancel();
        }
        handles.clear();
        plugin.getServer().getGlobalRegionScheduler().cancelTasks(plugin);
        plugin.getServer().getAsyncScheduler().cancelTasks(plugin);
    }

    private ScheduledHandle track(ScheduledTask task) {
        PaperHandle handle = new PaperHandle(task);
        handles.add(handle);
        return handle;
    }

    private static Consumer<ScheduledTask> consumer(Runnable task) {
        Runnable work = require(task);
        return scheduled -> work.run();
    }

    private static long delay(long ticks) {
        if (ticks < 0L) {
            throw new IllegalArgumentException("ticks must be non-negative");
        }
        return ticks == 0L ? 1L : ticks;
    }

    private static long period(long ticks) {
        if (ticks < 1L) {
            throw new IllegalArgumentException("periodTicks must be at least 1");
        }
        return ticks;
    }

    private static long ticksToMillis(long ticks) {
        return Math.max(0L, ticks) * TICK_MILLIS;
    }

    private static <T> T require(T value) {
        return Objects.requireNonNull(value);
    }

    private static final class PaperHandle implements ScheduledHandle {

        private final ScheduledTask task;

        private PaperHandle(ScheduledTask task) {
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

    private enum CancelledHandle implements ScheduledHandle {
        INSTANCE;

        @Override
        public void cancel() {
        }

        @Override
        public boolean cancelled() {
            return true;
        }
    }
}
