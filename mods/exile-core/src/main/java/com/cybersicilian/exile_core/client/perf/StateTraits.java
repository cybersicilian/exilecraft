package com.cybersicilian.exile_core.client.perf;

import java.lang.ref.WeakReference;
import net.minecraft.world.level.block.state.BlockBehaviour.OffsetFunction;
import net.minecraft.world.level.block.state.BlockBehaviour.StatePredicate;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

/** Immutable copies made after the map-color callback. Never keep mutable BlockBehaviour.Properties. */
public record StateTraits(boolean needsTool, StatePredicate conductor,
                          StatePredicate suffocating, StatePredicate blocking, StatePredicate post,
                          StatePredicate emissive, OffsetFunction offset, boolean particles,
                          NoteBlockInstrument sound, boolean replaceable) {
    private static final ThreadLocal<WeakReference<StateTraits>> LAST = new ThreadLocal<>();

    public static StateTraits snapshot(boolean needsTool, StatePredicate a,
                                       StatePredicate b, StatePredicate c, StatePredicate d, StatePredicate e,
                                       OffsetFunction offset, boolean particles, NoteBlockInstrument sound,
                                       boolean replaceable) {
        var ref = LAST.get();
        var prior = ref == null ? null : ref.get();
        if (prior != null && prior.needsTool == needsTool && prior.conductor == a
                && prior.suffocating == b && prior.blocking == c && prior.post == d && prior.emissive == e
                && prior.offset == offset && prior.particles == particles && prior.sound == sound
                && prior.replaceable == replaceable) return prior;
        var result = new StateTraits(needsTool, a, b, c, d, e, offset, particles, sound, replaceable);
        LAST.set(new WeakReference<>(result));
        return result;
    }

    // Light and map-color callbacks can inspect the state before these fields are assigned.
    public static boolean needsTool(StateTraits row) { return row != null && row.needsTool; }
    public static StatePredicate conductor(StateTraits row) { return row == null ? null : row.conductor; }
    public static StatePredicate suffocating(StateTraits row) { return row == null ? null : row.suffocating; }
    public static StatePredicate blocking(StateTraits row) { return row == null ? null : row.blocking; }
    public static StatePredicate post(StateTraits row) { return row == null ? null : row.post; }
    public static StatePredicate emissive(StateTraits row) { return row == null ? null : row.emissive; }
    public static OffsetFunction offset(StateTraits row) { return row == null ? null : row.offset; }
    public static boolean particles(StateTraits row) { return row != null && row.particles; }
    public static NoteBlockInstrument sound(StateTraits row) { return row == null ? null : row.sound; }
    public static boolean replaceable(StateTraits row) { return row != null && row.replaceable; }
}
