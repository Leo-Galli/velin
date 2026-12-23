package io.github.leogalli.velin.core.platform;

/**
 * Cancellable scheduled task owned by a {@link PlatformScheduler}.
 */
public interface ScheduledHandle {

    /**
     * Cancels the task if it is still scheduled.
     */
    void cancel();

    /**
     * Returns whether the task has been cancelled.
     *
     * @return {@code true} after {@link #cancel()}
     */
    boolean cancelled();
}
