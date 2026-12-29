package com.cybersicilian.exile_core.client.perf;

import java.lang.ref.WeakReference;
import net.minecraft.world.level.block.state.BlockBehaviour.OffsetFunction;
import net.minecraft.world.level.block.state.BlockBehaviour.StatePredicate;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.PushReaction;

/** Immutable copies made after the map-color callback. Never keep mutable BlockBehaviour.Properties. */
public record StateTraits(float destroySpeed, boolean needsTool, StatePredicate conductor,
                          StatePredicate suffocating, StatePredicate blocking, StatePredicate post,
                          StatePredicate emissive, OffsetFunction offset, boolean particles,
                          NoteBlockInstrument sound, boolean replaceable) {
    private static final ThreadLocal<WeakReference<StateTraits>> LAST = new ThreadLocal<>();

    public static StateTraits snapshot(float destroySpeed, boolean needsTool, StatePredicate a,
                                       StatePredicate b, StatePredicate c, StatePredicate d, StatePredicate e,
                                       OffsetFunction offset, boolean particles, NoteBlockInstrument sound,
                                       boolean replaceable) {
        var ref = LAST.get();
        var prior = ref == null ? null : ref.get();
        if (prior != null && Float.floatToRawIntBits(prior.destroySpeed) == Float.floatToRawIntBits(destroySpeed)
                && prior.needsTool == needsTool && prior.conductor == a
                && prior.suffocating == b && prior.blocking == c && prior.post == d && prior.emissive == e
                && prior.offset == offset && prior.particles == particles && prior.sound == sound
                && prior.replaceable == replaceable) return prior;
        var result = new StateTraits(destroySpeed, needsTool, a, b, c, d, e, offset, particles, sound, replaceable);
        LAST.set(new WeakReference<>(result));
        return result;
    }

    // These two values must already be visible during the map-color callback.
    // Zero is the constructor default (false, null). No ordinal is serialized.
    private static final PushReaction[] REACTIONS = PushReaction.values();

    public static byte packReaction(boolean flammable, PushReaction reaction) {
        int code = reaction == null ? 0 : reaction.ordinal() + 1;
        return (byte) ((code << 1) | (flammable ? 1 : 0));
    }

    public static boolean ignited(byte flags) { return (flags & 1) != 0; }
    public static PushReaction reaction(byte flags) {
        int code = Byte.toUnsignedInt(flags) >>> 1;
        return code == 0 ? null : REACTIONS[code - 1];
    }

    // Light and map-color callbacks can inspect the state before these fields are assigned.
    public static float speed(StateTraits row) { return row == null ? 0.0f : row.destroySpeed; }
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

    /** Additional layout trial. Each constructor write publishes the complete state so far.
     * The small initial rows contain no game references. Final rows are weakly cached. */
    public record Lit(int emission, boolean shape, boolean liquid, byte reaction, StateTraits traits) {
        private static final int SHAPE = 256, LIQUID = 512;
        private static final Lit[] INITIAL = initial();
        private static final ThreadLocal<WeakReference<Lit>[]> LAST_LIGHTS = ThreadLocal.withInitial(Lit::slots);

        private static Lit[] initial() {
            var rows = new Lit[64 * 16];
            for (int i = 0; i < rows.length; i++)
                rows[i] = new Lit(i & 15, (i & SHAPE) != 0, (i & LIQUID) != 0, (byte) (i >>> 4 & 15), null);
            return rows;
        }

        @SuppressWarnings("unchecked")
        private static WeakReference<Lit>[] slots() {
            return (WeakReference<Lit>[]) new WeakReference<?>[INITIAL.length];
        }

        private static Lit row(int emission, boolean shape, boolean liquid, byte reaction, StateTraits traits) {
            // In the common range use one slot per shape, liquid, reaction and light
            // combination. An XOR hash can miss on every state of a repeated grid.
            int slot = (shape ? SHAPE : 0) | (liquid ? LIQUID : 0) | ((reaction & 15) << 4) | (emission & 15);
            if (traits == null && emission >= 0 && emission < 16 && (reaction & 240) == 0)
                return INITIAL[slot];
            var cache = LAST_LIGHTS.get();
            var ref = cache[slot];
            var prior = ref == null ? null : ref.get();
            if (prior != null && prior.emission == emission && prior.shape == shape && prior.liquid == liquid
                    && prior.reaction == reaction && prior.traits == traits)
                return prior;
            var next = new Lit(emission, shape, liquid, reaction, traits);
            cache[slot] = new WeakReference<>(next);
            return next;
        }

        public static int light(Lit row) { return row == null ? 0 : row.emission; }
        public static boolean shape(Lit row) { return row != null && row.shape; }
        public static boolean liquid(Lit row) { return row != null && row.liquid; }
        public static byte reaction(Lit row) { return row == null ? 0 : row.reaction; }
        public static StateTraits late(Lit row) { return row == null ? null : row.traits; }

        public static Lit light(int value, Lit prior) {
            if (prior == null) return row(value, false, false, (byte) 0, null);
            return value == prior.emission ? prior : row(value, prior.shape, prior.liquid, prior.reaction, prior.traits);
        }

        // These three values are assigned once, in order, before the map-color callback.
        public static Lit shape(boolean value, Lit prior) {
            return value ? row(prior.emission, true, false, (byte) 0, null) : prior;
        }
        public static Lit liquid(boolean value, Lit prior) {
            return value ? row(prior.emission, prior.shape, true, (byte) 0, null) : prior;
        }
        public static Lit reaction(byte value, Lit prior) {
            return row(prior.emission, prior.shape, prior.liquid, value, null);
        }
        public static Lit late(StateTraits traits, Lit prior) {
            return row(prior.emission, prior.shape, prior.liquid, prior.reaction, traits);
        }
    }
}
