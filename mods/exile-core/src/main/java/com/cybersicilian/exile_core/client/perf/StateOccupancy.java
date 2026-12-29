package com.cybersicilian.exile_core.client.perf;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.ref.SoftReference;
import java.util.function.IntFunction;
import jdk.jfr.Event;
import jdk.jfr.Name;
import jdk.jfr.StackTrace;

/**
 * Private JFR diagnostic. Walk the registry in order, never calling a model getter or touching
 * a soft referent. Hold no states, models or snapshots between batches. A sweep is not atomic.
 */
final class StateOccupancy {
    static final int BATCH = 4096;
    private static final int HEADER_BYTES = headerBytes();
    private final VarHandle slots, model, frame, faces, traits, light, direct, values;
    private final Object emptyFaces, fullFaces, emptyRow, fullRow;
    private final IntFunction<?> byId;
    private Sweep sweep;
    private int cursor;

    StateOccupancy(Class<?> type, IntFunction<?> byId) throws ReflectiveOperationException {
        this.byId = byId;
        var lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup());
        emptyFaces = field(lookup, "moreculling$EMPTY_OCCLUSION_SHAPES").get();
        fullFaces = field(lookup, "moreculling$FULL_BLOCK_OCCLUSION_SHAPES").get();
        if (emptyFaces == null || fullFaces == null || emptyFaces == fullFaces)
            throw new NoSuchFieldException("invalid face arrays");
        slots = optional(lookup, "exile$slots");
        if (slots == null) {
            emptyRow = fullRow = null;
            model = field(lookup, "mfix$model");
            frame = field(lookup, "framedblocks$cache");
            faces = field(lookup, "moreculling$cullingShapesByFace");
            if (model.varType() != SoftReference.class) throw new NoSuchFieldException("model type");
        } else {
            if (slots.varType() != StateSlots.class) throw new NoSuchFieldException("slot type");
            model = frame = faces = null;
            emptyRow = field(lookup, "exile$slotEmpty").get();
            var full = optional(lookup, "exile$slotFull");
            fullRow = full == null ? null : full.get();
            if (emptyRow == null || full != null && fullRow == null) throw new NoSuchFieldException("shared rows");
        }
        traits = optional(lookup, "exile$traits");
        light = optional(lookup, "exile$lit");

        // StateHolder owns the optional FerriteCore view. Never invoke getValues(),
        // which would permanently open a map during the measurement.
        var holder = type.getSuperclass();
        var parent = holder == Object.class ? null : MethodHandles.privateLookupIn(holder, MethodHandles.lookup());
        direct = parent == null ? null : optional(parent, "exile$stateView$direct");
        values = direct == null ? null : field(parent, "values");
        if (direct != null && (direct.varType() != boolean.class
                || !java.util.Map.class.isAssignableFrom(values.varType())))
            throw new NoSuchFieldException("invalid deferred view fields");
    }

    // Read once on diagnostic startup. Unknown layouts still report counts.
    static int headerBytes() {
        try {
            var vm = java.lang.management.ManagementFactory.getPlatformMXBean(
                    com.sun.management.HotSpotDiagnosticMXBean.class);
            if (vm == null || !"8".equals(vm.getVMOption("ObjectAlignmentInBytes").getValue())
                    || !"true".equals(vm.getVMOption("UseCompressedOops").getValue())
                    || !"true".equals(vm.getVMOption("UseCompressedClassPointers").getValue())) return 0;
            return switch (Runtime.version().feature()) {
                case 21 -> 12;
                case 25 -> switch (vm.getVMOption("UseCompactObjectHeaders").getValue()) {
                    case "true" -> 8;
                    case "false" -> 12;
                    default -> 0;
                };
                default -> 0;
            };
        } catch (RuntimeException | LinkageError unavailable) {
            return 0;
        }
    }

    private static VarHandle field(MethodHandles.Lookup lookup, String name) throws ReflectiveOperationException {
        return lookup.unreflectVarHandle(lookup.lookupClass().getDeclaredField(name));
    }

    private static VarHandle optional(MethodHandles.Lookup lookup, String name) throws ReflectiveOperationException {
        try { return field(lookup, name); }
        catch (NoSuchFieldException absent) { return null; }
    }

    // Only complete, consecutive title or in-world scans are emitted. A screen change, gap,
    // visit change or registry resize discards partial counts. Null registry holes invalidate a scan.
    void sample(long sequence, String scene, int visit, int size) {
        if (size <= 0 || !("game".equals(scene) || "title".equals(scene))) {
            sweep = null;
            return;
        }
        if (sweep == null || sweep.lastFrame + 1 != sequence || sweep.visit != visit
                || sweep.states != size || !scene.equals(sweep.scene)) {
            cursor = 0;
            sweep = new Sweep();
            sweep.firstFrame = sequence;
            sweep.states = size;
            sweep.scene = scene;
            sweep.visit = visit;
            sweep.headerBytes = HEADER_BYTES;
            sweep.views = direct != null;
            sweep.packed = slots != null;
            sweep.traits = traits != null;
            sweep.lighting = light != null;
            sweep.begin();
        }
        sweep.lastFrame = sequence;
        int end = cursor + Math.min(BATCH, size - cursor);
        Object previous = null;
        while (cursor < end) {
            Object state = byId.apply(cursor++);
            if (state == null) throw new IllegalStateException("incomplete state registry");
            SoftReference<?> ref;
            Object cache, array;
            if (slots == null) {
                ref = (SoftReference<?>) model.getVolatile(state);
                cache = frame.get(state);
                array = faces.get(state);
            } else {
                StateSlots row = (StateSlots) slots.getVolatile(state);
                if (row != null && row != emptyRow && row != fullRow) sweep.privateRows++;
                ref = StateSlots.model(row);
                cache = StateSlots.frame(row);
                array = StateSlots.faces(row);
            }
            if (ref != null) {
                if (ref.refersTo(null)) sweep.cleared++;
                else sweep.present++;
            }
            if (cache != null) sweep.framed++;
            if (array == fullFaces) sweep.full++;
            boolean custom = array != null && array != emptyFaces && array != fullFaces;
            if (custom) sweep.custom++;
            // Count overlap once, including cleared references until their field is reset.
            if (ref != null || cache != null || custom) sweep.needsRow++;
            if (direct != null && (boolean) direct.get(state)) {
                sweep.directViews++;
                if (values.getVolatile(state) == null) sweep.unopenedViews++;
            }
            if (traits != null) {
                Object current = traits.get(state);
                if (current == null) throw new IllegalStateException("missing state traits");
                if (current != previous) sweep.traitRuns++;
                previous = current;
            }
        }
        if (cursor == size) {
            sweep.commit();
            sweep = null;
        }
    }

    @Name("exilecraft.StateOccupancy")
    @StackTrace(false)
    static final class Sweep extends Event {
        long firstFrame, lastFrame;
        String scene;
        int visit, states;
        boolean packed, traits, lighting, views;
        int headerBytes, directViews, unopenedViews;
        int present, cleared, framed, full, custom, needsRow, privateRows, traitRuns;
    }
}
