package com.cybersicilian.exile_core.client.perf;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.ref.SoftReference;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The references themselves are immutable. Their contents and lifetimes belong to the original mods. */
public record StateSlots(SoftReference<?> model, Object frame, VoxelShape[] faces) {
    public static VarHandle bind(MethodHandles.Lookup owner) throws ReflectiveOperationException {
        return owner.findVarHandle(owner.lookupClass(), "exile$slots", StateSlots.class);
    }

    public static StateSlots shared(VoxelShape[] faces) { return new StateSlots(null, null, faces); }

    // Calls during construction can precede the initial empty-shape assignment.
    public static SoftReference<?> model(StateSlots row) { return row == null ? null : row.model; }
    public static Object frame(StateSlots row) { return row == null ? null : row.frame; }
    public static VoxelShape[] faces(StateSlots row) { return row == null ? null : row.faces; }

    // Do not acquire a state monitor while a model loader may hold its own lock.
    // Copy the soft reference without ever calling get() or keeping the model alive.
    public static void write(Object state, Object value, VarHandle field, StateSlots empty, StateSlots full, int slot) {
        StateSlots old, next;
        do {
            old = (StateSlots) field.getVolatile(state);
            var model = slot == 0 ? (SoftReference<?>) value : model(old);
            var frame = slot == 1 ? value : frame(old);
            var faces = slot == 2 ? (VoxelShape[]) value : faces(old);
            // The constructor writes a null frame after the empty faces. When already
            // null the volatile load is its linearization point. Model writes, including
            // null, must still publish with the original volatile semantics.
            if (slot == 1 && value == null && frame(old) == null) return;
            if (model == model(old) && frame == frame(old) && faces == faces(old)) next = old;
            else if (model == null && frame == null && faces == null) next = null;
            else if (model == null && frame == null && empty != null && faces == empty.faces) next = empty;
            else if (model == null && frame == null && full != null && faces == full.faces) next = full;
            else next = new StateSlots(model, frame, faces);
        } while (!field.compareAndSet(state, old, next));
    }
}
