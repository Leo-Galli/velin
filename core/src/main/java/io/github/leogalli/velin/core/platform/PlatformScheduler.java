package io.github.leogalli.velin.core.platform;

import org.bukkit.Location;
import org.bukkit.entity.Entity;

/**
 * Folia-aware scheduler used by every Velin runtime path that touches the server.
 *
 * <p>Global tasks are plugin-wide bookkeeping that must not mutate a world.
 * Location tasks own arena region work such as ball spawn and match ticks.
 * Entity tasks follow a display, interaction, or player across regions.
 * Async tasks cover SQL, pack HTTP, and rating recalculation, and must not call
 * the Bukkit API.
 *
 * <p>Paper and Folia implementations map these methods onto
 * {@code GlobalRegionScheduler}, {@code RegionScheduler}, {@code EntityScheduler},
 * and {@code AsyncScheduler}. The Spigot fallback runs every non-async method on
 * the Bukkit main thread.
 */
public interface PlatformScheduler {

    /**
     * Runs a task on the global region. When the caller already owns the global
     * region the task may run immediately; otherwise it runs on the next global tick.
     *
     * @param task work that does not touch a world or entity
     */
    void runGlobal(Runnable task);

    /**
     * Runs a task on the global region after {@code ticks} ticks.
     *
     * @param task work that does not touch a world or entity
     * @param ticks delay in ticks, zero meaning the next tick
     */
    void runGlobalLater(Runnable task, long ticks);

    /**
     * Repeats a task on the global region.
     *
     * @param task work that does not touch a world or entity
     * @param delayTicks initial delay
     * @param periodTicks period, at least {@code 1}
     * @return cancellable handle
     */
    ScheduledHandle runGlobalTimer(Runnable task, long delayTicks, long periodTicks);

    /**
     * Runs a task on the region that owns {@code location}.
     *
     * @param location region key
     * @param task arena or world work for that region
     */
    void runAt(Location location, Runnable task);

    /**
     * Repeats a task on the region that owns {@code location}.
     *
     * @param location region key
     * @param task arena or world work for that region
     * @param delayTicks initial delay
     * @param periodTicks period, at least {@code 1}
     * @return cancellable handle
     */
    ScheduledHandle runAtTimer(Location location, Runnable task, long delayTicks, long periodTicks);

    /**
     * Runs a task on the entity's owning scheduler so the work follows the entity.
     *
     * @param entity target entity
     * @param task entity mutation
     */
    void runOn(Entity entity, Runnable task);

    /**
     * Repeats a task on the entity's owning scheduler.
     *
     * @param entity target entity
     * @param task entity mutation
     * @param delayTicks initial delay
     * @param periodTicks period, at least {@code 1}
     * @return cancellable handle
     */
    ScheduledHandle runOnTimer(Entity entity, Runnable task, long delayTicks, long periodTicks);

    /**
     * Runs a task off the server tick. The task must not call the Bukkit API.
     *
     * @param task asynchronous work
     */
    void runAsync(Runnable task);

    /**
     * Repeats an asynchronous task. Period is converted from ticks at 50 ms each.
     *
     * @param task asynchronous work that must not call the Bukkit API
     * @param delayTicks initial delay in ticks
     * @param periodTicks period in ticks, at least {@code 1}
     * @return cancellable handle
     */
    ScheduledHandle runAsyncTimer(Runnable task, long delayTicks, long periodTicks);

    /**
     * Cancels every task this scheduler still tracks.
     */
    void cancelAll();
}
