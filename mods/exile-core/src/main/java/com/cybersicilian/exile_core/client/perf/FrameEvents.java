package com.cybersicilian.exile_core.client.perf;

import java.lang.management.ManagementFactory;
import jdk.jfr.Category;
import jdk.jfr.Enabled;
import jdk.jfr.Event;
import jdk.jfr.EventType;
import jdk.jfr.FlightRecorder;
import jdk.jfr.Name;
import jdk.jfr.StackTrace;

/** Render thread only. Never starts Flight Recorder. The benchmark opts in with tools/perf/play.jfc. */
final class FrameEvents {
    private FrameEvents() {}
    static final boolean OCCUPANCY = Boolean.getBoolean("exilecraft.diagnostic.stateOccupancy");

    // Initializing an Event subclass itself can start the recorder. Keep both types behind this check.
    private static final class Types {
        static final EventType FRAME = EventType.getEventType(Frame.class);
        static final EventType STATE = EventType.getEventType(State.class);
    }

    static boolean enabled() {
        return FlightRecorder.isInitialized() && Types.FRAME.isEnabled();
    }

    static boolean states() {
        return FlightRecorder.isInitialized() && Types.STATE.isEnabled();
    }

    @Name("exilecraft.ClientFrame")
    @Category("Exilecraft")
    @Enabled(false)
    @StackTrace(false)
    static final class Frame extends Event {
        long sequence;
        long clockNanos;
        int visit;
        String scene;
        boolean active;
        boolean focused;
        String world;
        boolean alive;
        boolean moving;
        boolean hud;
        int width;
        int height;
        int camera;
        int distance;
        int limit;
        boolean vsync;
    }

    @Name("exilecraft.ClientState")
    @Category("Exilecraft")
    @Enabled(false)
    @StackTrace(false)
    static final class State extends Event {
        long sequence;
        long pid;
        long processStart;
        String javaVersion;
        boolean attribution;
        long heapLimit;
        long heapUsed;
        long heapCommitted;
        int processors;
        boolean compact;
        int entities;
        int sections;
        long serverTickNanos;
        String shaders;
        String graphics;
        String mods;
        long renderCpuNanos = -1;
        long renderAllocatedBytes = -1;

        // Evaluate only for the opt-in state event. Never record the argument list, keys or log paths.
        private static final boolean ATTRIBUTION = OCCUPANCY
                || System.getProperty("exilecraft.diagnostic.textureKeys") != null
                || ManagementFactory.getRuntimeMXBean().getInputArguments().stream().anyMatch(arg ->
                    arg.equals("-verbose:class") || (arg.startsWith("-Xlog:")
                        && (arg.contains("class+load") || arg.contains("load+class"))));
        private static final String VERSION = Runtime.version().toString();

        void sampleJvm() {
            javaVersion = VERSION;
            attribution = ATTRIBUTION;
            pid = ProcessHandle.current().pid();
            processStart = ManagementFactory.getRuntimeMXBean().getStartTime();
            var rt = Runtime.getRuntime();
            heapLimit = rt.maxMemory();
            heapCommitted = rt.totalMemory();
            heapUsed = heapCommitted - rt.freeMemory();
            processors = rt.availableProcessors();

            // Read existing counters only. Enabling extra JVM profiling would change the test.
            var threads = ManagementFactory.getThreadMXBean();
            if (threads.isCurrentThreadCpuTimeSupported() && threads.isThreadCpuTimeEnabled())
                renderCpuNanos = threads.getCurrentThreadCpuTime();
            try {
                if (threads instanceof com.sun.management.ThreadMXBean ext && ext.isThreadAllocatedMemorySupported()
                        && ext.isThreadAllocatedMemoryEnabled()) renderAllocatedBytes = ext.getCurrentThreadAllocatedBytes();
            } catch (LinkageError | UnsupportedOperationException ignored) {
                // A trimmed runtime may omit jdk.management.
            }
        }
    }
}
