package io.github.leogalli.velin.core.platform;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.Entity;

/**
 * In-memory scheduler that records lanes and runs tasks immediately.
 */
public final class FakePlatformScheduler implements PlatformScheduler {

    private final List<String> lanes = new ArrayList<>();
    private boolean cancelled;

    /**
     * Recorded lane names in call order.
     *
     * @return lane log
     */
    public List<String> lanes() {
        return List.copyOf(lanes);
    }

    @Override
    public void runGlobal(Runnable task) {
        lanes.add("global");
        task.run();
    }

    @Override
    public void runGlobalLater(Runnable task, long ticks) {
        lanes.add("globalLater:" + ticks);
        task.run();
    }

    @Override
    public ScheduledHandle runGlobalTimer(Runnable task, long delayTicks, long periodTicks) {
        lanes.add("globalTimer");
        task.run();
        return new FakeHandle();
    }

    @Override
    public void runAt(Location location, Runnable task) {
        lanes.add("region");
        task.run();
    }

    @Override
    public ScheduledHandle runAtTimer(Location location, Runnable task, long delayTicks, long periodTicks) {
        lanes.add("regionTimer");
        task.run();
        return new FakeHandle();
    }

    @Override
    public void runOn(Entity entity, Runnable task) {
        lanes.add("entity");
        task.run();
    }

    @Override
    public ScheduledHandle runOnTimer(Entity entity, Runnable task, long delayTicks, long periodTicks) {
        lanes.add("entityTimer");
        task.run();
        return new FakeHandle();
    }

    @Override
    public void runAsync(Runnable task) {
        lanes.add("async");
        task.run();
    }

    @Override
    public ScheduledHandle runAsyncTimer(Runnable task, long delayTicks, long periodTicks) {
        lanes.add("asyncTimer");
        task.run();
        return new FakeHandle();
    }

    @Override
    public void cancelAll() {
        cancelled = true;
    }

    /**
     * Returns whether {@link #cancelAll()} was invoked.
     *
     * @return cancelled flag
     */
    public boolean cancelled() {
        return cancelled;
    }

    private static final class FakeHandle implements ScheduledHandle {

        private boolean cancelled;

        @Override
        public void cancel() {
            cancelled = true;
        }

        @Override
        public boolean cancelled() {
            return cancelled;
        }
    }
}
