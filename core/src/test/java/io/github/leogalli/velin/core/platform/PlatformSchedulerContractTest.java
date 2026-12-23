package io.github.leogalli.velin.core.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PlatformSchedulerContractTest {

    @Test
    void fakeSchedulerRunsEveryLaneAndCancels() {
        FakePlatformScheduler scheduler = new FakePlatformScheduler();
        AtomicInteger ran = new AtomicInteger();
        scheduler.runGlobal(ran::incrementAndGet);
        scheduler.runGlobalLater(ran::incrementAndGet, 2L);
        ScheduledHandle globalTimer = scheduler.runGlobalTimer(ran::incrementAndGet, 1L, 1L);
        scheduler.runAt(null, ran::incrementAndGet);
        scheduler.runAtTimer(null, ran::incrementAndGet, 1L, 1L);
        scheduler.runOn(null, ran::incrementAndGet);
        scheduler.runOnTimer(null, ran::incrementAndGet, 1L, 1L);
        scheduler.runAsync(ran::incrementAndGet);
        scheduler.runAsyncTimer(ran::incrementAndGet, 1L, 1L);
        globalTimer.cancel();
        scheduler.cancelAll();

        assertEquals(9, ran.get());
        assertEquals(
                List.of(
                        "global",
                        "globalLater:2",
                        "globalTimer",
                        "region",
                        "regionTimer",
                        "entity",
                        "entityTimer",
                        "async",
                        "asyncTimer"),
                scheduler.lanes());
        assertTrue(globalTimer.cancelled());
        assertTrue(scheduler.cancelled());
    }
}
