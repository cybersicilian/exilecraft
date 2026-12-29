package com.cybersicilian.exile_core.client.perf;

import java.lang.ref.SoftReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import jdk.jfr.Configuration;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Exercise the same reader with a real transformed cache and an instrumented ordinary layout. */
public final class CheckOccupancy {
    private static final String EVENT = "exilecraft.StateOccupancy";
    private static final Object MODEL = new Object();
    private static final VoxelShape[] FULL = new VoxelShape[6];
    private static final VoxelShape[] EMPTY = new VoxelShape[6];

    private static class Holder {
        boolean exile$stateView$direct;
        volatile java.util.Map<?, ?> values;
        public java.util.Map<?, ?> getValues() { throw new AssertionError("opened a deferred view"); }
    }

    private static class Plain extends Holder {
        private static final VoxelShape[] moreculling$EMPTY_OCCLUSION_SHAPES = EMPTY;
        private static final VoxelShape[] moreculling$FULL_BLOCK_OCCLUSION_SHAPES = FULL;
        private volatile SoftReference<?> mfix$model;
        private Object framedblocks$cache;
        private VoxelShape[] moreculling$cullingShapesByFace = EMPTY;
        private final Object exile$traits = MODEL;
    }

    private static class Ref extends SoftReference<Object> {
        Ref() { super(MODEL); }
        @Override public Object get() { throw new AssertionError("query refreshed soft reference"); }
    }

    private static List<RecordedEvent> record(Path config, Runnable work) throws Exception {
        Path file = Files.createTempFile(Path.of("."), "occupancy-", ".jfr");
        try (var r = new Recording(Configuration.create(config))) {
            r.start();
            work.run();
            r.stop();
            r.dump(file);
            return RecordingFile.readAllEvents(file).stream()
                    .filter(e -> EVENT.equals(e.getEventType().getName())).toList();
        } finally { Files.deleteIfExists(file); }
    }

    public static void packed(Class<?> type, Object active, Object blank, Path config) throws Exception {
        var probe = new StateOccupancy(type, i -> i == 0 ? active : blank);
        var list = record(config, () -> probe.sample(3, "title", 0, 2));
        assert list.size() == 1;
        var e = list.getFirst();
        assert !e.getBoolean("views") && e.getInt("directViews") == 0 && e.getInt("unopenedViews") == 0;
        assert e.getBoolean("packed") && e.getInt("privateRows") == 1 && e.getInt("needsRow") == 1;
        assert e.getInt("present") == 1 && e.getInt("custom") == 1 && e.getInt("framed") == 1;
        System.out.println("PASS current generated state slots, combined private row counted once");
    }

    public static void main(String[] args) throws Exception {
        if (!CheckOccupancy.class.desiredAssertionStatus()) throw new AssertionError();
        var state = new FrameEvents.State();
        state.sampleJvm();
        assert state.attribution == Boolean.parseBoolean(args[1]);
        if (!state.attribution) {
            System.out.println("PASS diagnostic disabled");
            return;
        }
        try {
            new StateOccupancy(CheckOccupancy.class, i -> null);
            throw new AssertionError("accepted unfamiliar layout");
        } catch (NoSuchFieldException expected) {}
        var active = new Plain();
        active.exile$stateView$direct = true;
        active.mfix$model = new Ref();
        active.framedblocks$cache = new Object();
        active.moreculling$cullingShapesByFace = FULL.clone();
        var cleared = new Plain();
        cleared.mfix$model = new Ref();
        cleared.mfix$model.clear();
        var full = new Plain();
        full.exile$stateView$direct = true;
        full.values = java.util.Map.of();
        full.moreculling$cullingShapesByFace = FULL;
        var blank = new Plain();
        var probe = new StateOccupancy(Plain.class, i -> switch (i & 3) {
            case 0 -> active;
            case 1 -> cleared;
            case 2 -> full;
            default -> blank;
        });
        var list = record(Path.of(args[0]), () -> {
            int n = StateOccupancy.BATCH + 1;
            probe.sample(1, "title", 0, n);
            probe.sample(2, "overlay", 0, n);
            probe.sample(3, "game", 1, n);
            probe.sample(5, "game", 1, n);
            probe.sample(6, "game", 2, n);
            probe.sample(7, "game", 2, n + 1);
            probe.sample(8, "game", 2, n);
            probe.sample(9, "game", 2, n);
            probe.sample(10, "game", 2, 0);
            for (int i = 0; i < 588; i++) probe.sample(11+i, "title", 0, 2405090);
        });
        assert list.size() == 2;
        var e = list.getFirst();
        int q = StateOccupancy.BATCH / 4;
        assert e.getInt("headerBytes") == 12 && e.getBoolean("views");
        assert e.getInt("directViews") == 2*q+1 && e.getInt("unopenedViews") == q+1;
        assert active.values == null;
        assert !e.getBoolean("packed") && e.getLong("firstFrame") == 8 && e.getLong("lastFrame") == 9;
        assert e.getInt("visit") == 2 && e.getInt("states") == 4*q+1;
        assert e.getInt("framed") == q+1 && e.getInt("custom") == q+1 && e.getInt("full") == q;
        assert e.getInt("present") == q+1 && e.getInt("cleared") == q && e.getInt("needsRow") == 2*q+1;
        assert e.getInt("privateRows") == 0 && e.getInt("traitRuns") == 2 && e.getBoolean("traits");
        var all = list.getLast();
        assert all.getInt("present") == 601273 && all.getInt("cleared") == 601273;
        assert all.getInt("needsRow") == 1202546 && all.getInt("traitRuns") == 588;
        System.out.println("PASS timing exclusion, interrupted sweeps, 2405090 state visits, no SoftReference.get");
    }
}
