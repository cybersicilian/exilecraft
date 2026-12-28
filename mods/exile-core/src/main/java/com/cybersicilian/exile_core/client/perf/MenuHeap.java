package com.cybersicilian.exile_core.client.perf;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.VMOption;
import java.lang.management.ManagementFactory;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

/** A single idle G1 opportunity after loading or leaving a world. No explicit GC, no lower heap cap. */
final class MenuHeap {
    private MenuHeap() {}

    static final class Window {
        private boolean pending = true;
        private long since;
        private volatile boolean menu;
        private volatile boolean running;

        /** Called on the client thread only. Loading screens do not count as idle. */
        boolean ready(boolean world, boolean idle, long now) {
            if (world) pending = true;
            if (!idle || world) {
                menu = false;
                since = 0;
                return false;
            }
            if (!pending || running) return false;
            if (since == 0) since = now;
            if (now - since < 4_000_000_000L) return false;
            pending = false;
            menu = true;
            return true;
        }

        void start() {
            running = true;
            Thread.ofPlatform().daemon(true).name("Menu heap").start(() -> {
                try {
                    idle(() -> menu);
                } catch (RuntimeException | LinkageError unavailable) {
                    // A stripped runtime, incompatible collector or restricted VM keeps its normal policy.
                    System.getLogger("Exilecraft").log(System.Logger.Level.DEBUG, "Menu heap unavailable", unavailable);
                } finally {
                    running = false;
                }
            });
        }
    }

    private static final String MIN = "MinHeapFreeRatio", MAX = "MaxHeapFreeRatio", PERIOD = "G1PeriodicGCInterval";

    private static boolean available(HotSpotDiagnosticMXBean vm, String key, String expected) {
        var opt = vm.getVMOption(key);
        return opt.isWriteable() && expected.equals(opt.getValue())
                && (opt.getOrigin() == VMOption.Origin.DEFAULT || opt.getOrigin() == VMOption.Origin.MANAGEMENT);
    }

    /** Do not overwrite an intervening change from a management console. */
    private static void reset(HotSpotDiagnosticMXBean vm, String key, String ours, String before) {
        if (available(vm, key, ours)) vm.setVMOption(key, before);
    }

    static void idle(BooleanSupplier stillIdle) {
        var vm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        if (vm == null || !"true".equals(vm.getVMOption("UseG1GC").getValue())
                || !"true".equals(vm.getVMOption("G1PeriodicGCInvokesConcurrent").getValue())
                || !available(vm, MIN, "40") || !available(vm, MAX, "70") || !available(vm, PERIOD, "0")) return;
        var cycles = ManagementFactory.getGarbageCollectorMXBeans().stream()
                .filter(g -> "G1 Concurrent GC".equals(g.getName())).findFirst().orElse(null);
        if (cycles == null || !stillIdle.getAsBoolean()) return;
        long before = cycles.getCollectionCount();
        if (before < 0) return;
        // G1 may be finishing mixed collections at the end of loading. Allow at most a few
        // idle opportunities and stop on the first concurrent cycle.
        long start = System.nanoTime();
        vm.setVMOption(MIN, "3");
        try {
            vm.setVMOption(MAX, "6");
            try {
                vm.setVMOption(PERIOD, "2000");
                try {
                    while (waiting(start, stillIdle) && cycles.getCollectionCount() == before) {
                        LockSupport.parkNanos(50_000_000L);
                    }
                } finally {
                    reset(vm, PERIOD, "2000", "0");
                }
            } finally {
                reset(vm, MAX, "6", "70");
            }
        } finally {
            reset(vm, MIN, "3", "40");
        }
    }

    private static boolean waiting(long start, BooleanSupplier idle) {
        return System.nanoTime() - start < 6_500_000_000L && !Thread.currentThread().isInterrupted() && idle.getAsBoolean();
    }
}
