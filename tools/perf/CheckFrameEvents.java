package com.cybersicilian.exile_core.client.perf;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import jdk.jfr.Configuration;
import jdk.jfr.FlightRecorder;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;

/** Java 21 fixture. No game, native libraries, display, login or connection required. */
public final class CheckFrameEvents {
    public static void main(String[] args) throws Exception {
        boolean initialized = FlightRecorder.isInitialized();
        for (int i = 0; i < 100_000; i++) check(!FrameEvents.enabled() && !FrameEvents.states());
        check(FlightRecorder.isInitialized() == initialized);
        if (args.length == 3 && !Boolean.parseBoolean(args[2])) try (var unrelated = new Recording()) {
            unrelated.start();
            check(!FrameEvents.enabled() && !FrameEvents.states());
            unrelated.stop();
        }
        var path = Path.of(args[1]);
        int count = 0;
        try (var r = new Recording(Configuration.create(Path.of(args[0])))) {
            r.start();
            check(FrameEvents.enabled() && FrameEvents.states());
            long start = System.nanoTime();
            long next = start;
            do {
                var f = new FrameEvents.Frame();
                f.sequence = ++count;
                f.clockNanos = System.nanoTime();
                f.visit = 1;
                f.scene = "game";
                f.active = f.focused = f.alive = f.hud = true;
                f.world = "remote";
                f.width = 1708;
                f.height = 960;
                f.distance = 5;
                f.limit = 90;
                f.commit();
                if (f.clockNanos >= next) {
                    var s = new FrameEvents.State();
                    s.sequence = f.sequence;
                    s.sampleJvm();
                    s.compact = true;
                    s.shaders = "off";
                    s.graphics = "2,5,FAST,ALL";
                    s.serverTickNanos = -1;
                    s.mods = "iris,minecraft,neoforge";
                    s.commit();
                    next += 1_000_000_000L;
                }
                Thread.sleep(5);
            } while (System.nanoTime() - start < 3_300_000_000L);
            r.stop();
            r.dump(path);
        }
        check(!FrameEvents.enabled() && !FrameEvents.states());
        var types = new HashSet<String>();
        int frames = 0;
        long[] stamps = new long[count];
        int reordered = 0;
        try (var data = new RecordingFile(path)) {
            while (data.hasMoreEvents()) {
                var e = data.readEvent();
                String name = e.getEventType().getName();
                types.add(name);
                check(!Set.of("jdk.JVMInformation", "jdk.InitialSystemProperty", "jdk.InitialEnvironmentVariable",
                        "jdk.ProcessStart", "jdk.FileRead", "jdk.SocketRead").contains(name));
                if (name.equals("exilecraft.ClientState")) {
                    check(e.getString("javaVersion").equals(Runtime.version().toString()));
                    check(e.getBoolean("attribution") == Boolean.getBoolean("expectAttribution"));
                }
                if (name.equals("exilecraft.ClientFrame")) {
                    // RecordingFile iterates buffers, not necessarily in commit order.
                    int i = Math.toIntExact(e.getLong("sequence")) - 1;
                    if (i != frames++) reordered++;
                    check(e.getStackTrace() == null && stamps[i] == 0);
                    stamps[i] = e.getLong("clockNanos");
                }
            }
        }
        check(frames == count && frames > 30 && types.contains("exilecraft.ClientState"));
        for (int i = 1; i < count; i++) check(stamps[i] > stamps[i-1]);
        if (args.length > 2) {
            boolean nmt = Boolean.parseBoolean(args[2]);
            check(types.contains("jdk.NativeMemoryUsageTotal") == nmt);
            check(types.contains("jdk.NativeMemoryUsage") == nmt);
        }
        System.out.println("PASS lazy startup, explicit opt-in, shutdown, " + count + " frames, " + reordered + " out of order, event kinds " + types);
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }
}
