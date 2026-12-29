package com.cybersicilian.exile_core.client.optional;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.doubles.DoubleArrays;
import it.unimi.dsi.fastutil.objects.AbstractObjectList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.List;
import java.util.RandomAccess;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeLocation;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Editable per-axis lists for bundled GeckoLib animations, after constant key sharing. */
public final class PackedKeyframes extends AbstractObjectList<Keyframe<MathValue>> implements RandomAccess {
    private static final int STEP = 8;
    private static final Keyframe<?>[] EMPTY = new Keyframe<?>[0];

    // GeckoLib compares hashes in Keyframe.equals. Require the exact same references in order.
    private static final Hash.Strategy<Keyframe<?>[]> IDENTITY = new Hash.Strategy<>() {
        @Override public int hashCode(Keyframe<?>[] a) {
            int hash = 1;
            for (var k : a) hash = 31 * hash + System.identityHashCode(k);
            return hash;
        }
        @Override public boolean equals(Keyframe<?>[] a, Keyframe<?>[] b) {
            if (a == b) return true;
            if (a == null || b == null || a.length != b.length) return false;
            for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
            return true;
        }
    };

    // Empty axes outnumber populated tracks. Keep their identity and mutability
    // without allocating fields for keys or a time index until somebody edits.
    private static final class EmptyAxis extends AbstractObjectList<Keyframe<MathValue>> implements RandomAccess {
        private ObjectArrayList<Keyframe<MathValue>> edits;

        private ObjectArrayList<Keyframe<MathValue>> edit() {
            if (edits == null) edits = new ObjectArrayList<>(1);
            return edits;
        }

        @Override public int size() { return edits == null ? 0 : edits.size(); }
        @Override public Keyframe<MathValue> get(int i) {
            ensureRestrictedIndex(i);
            return edits.get(i);
        }
        @Override public Keyframe<MathValue> set(int i, Keyframe<MathValue> k) { return edit().set(i, k); }
        @Override public void add(int i, Keyframe<MathValue> k) { edit().add(i, k); }
        @Override public Keyframe<MathValue> remove(int i) { return edit().remove(i); }
    }

    // A single-use linear key needs only its endpoint when it starts where the last
    // one ended. Retain shared frames and discontinuities verbatim. Never reconstruct
    // durations by subtracting cumulative times (rounding, negative zero).
    private record LinearRow(MathValue first, double[] lengths) {}

    // Only the private Object[] of a LinearRow is written in place. Shared
    // Keyframe[] arrays stay read-only. A null state publishes the completed row.
    private Object[] keys;
    private double[] ends;
    private volatile Object state; // LinearRow before first read, ObjectArrayList after first edit.

    private PackedKeyframes(Object[] keys, double[] ends, LinearRow pending) {
        this.keys = keys;
        this.ends = ends;
        this.state = pending;
    }

    private synchronized void expand() {
        if (!(state instanceof LinearRow linear)) return;
        MathValue start = linear.first;
        for (int i = 0; i < keys.length; i++) {
            if (keys[i] instanceof Keyframe<?> frame) {
                start = frame.endValue();
            } else {
                MathValue end = (MathValue) keys[i];
                keys[i] = new Keyframe<>(linear.lengths[i], start, end, EasingType.LINEAR, List.of());
                start = end;
            }
        }
        state = null;
    }

    public static void compact(BakedAnimations file) {
        var pool = new Pool();
        CompactAnimationKeys.compact(file, pool.repeated);
        for (var clip : file.animations().values()) {
            var bones = clip.boneAnimations();
            for (int i = 0; i < bones.length; i++) {
                var b = bones[i];
                bones[i] = new BoneAnimation(pool.names.addOrGet(b.boneName()), pool.stack(b.rotationKeyFrames()),
                        pool.stack(b.positionKeyFrames()), pool.stack(b.scaleKeyFrames()));
            }
        }
    }

    // One resource per pool. Only the arrays and names escape the bake.
    private static final class Pool {
        final ReferenceOpenHashSet<Keyframe<MathValue>> repeated = new ReferenceOpenHashSet<>();
        final ObjectOpenHashSet<String> names = new ObjectOpenHashSet<>();
        final ObjectOpenCustomHashSet<Keyframe<?>[]> rows = new ObjectOpenCustomHashSet<>(IDENTITY);
        final ObjectOpenCustomHashSet<double[]> times = new ObjectOpenCustomHashSet<>(DoubleArrays.HASH_STRATEGY);

        KeyframeStack<Keyframe<MathValue>> stack(KeyframeStack<Keyframe<MathValue>> stack) {
            return new KeyframeStack<>(axis(stack.xKeyframes()), axis(stack.yKeyframes()), axis(stack.zKeyframes()));
        }

        List<Keyframe<MathValue>> axis(List<Keyframe<MathValue>> axis) {
            if (axis.getClass() != ObjectArrayList.class) return axis;
            if (axis.isEmpty()) return new EmptyAxis();
            int n = axis.size();
            boolean candidate = n >= 5 && n <= 512;
            int singles = 0;
            double[] index = n < STEP * 3 ? null : new double[(n - 1) / STEP];
            double time = 0;
            for (int i = 0; i < axis.size(); i++) {
                var key = axis.get(i);
                if (!CompactAnimationKeys.supported(key)
                        || !(key.startValue() instanceof Constant) || !(key.endValue() instanceof Constant)
                        || key.length() < 0) return axis;
                if (candidate && canPack(axis, i)) singles++;
                time += key.length();
                if (!Double.isFinite(time)) return axis;
                if (index != null && (i + 1) % STEP == 0 && i + 1 < axis.size()) index[i / STEP] = time;
            }
            double[] ends = index == null ? null : times.addOrGet(index);
            // Bound first-touch work and skip rows where arrays could cost more than the keys.
            if (singles >= 5 && singles > n / 2) {
                Object[] values = new Object[n];
                double[] lengths = new double[n];
                for (int i = 0; i < n; i++) {
                    var key = axis.get(i);
                    values[i] = canPack(axis, i) ? key.endValue() : key;
                    lengths[i] = key.length();
                }
                return new PackedKeyframes(values, ends,
                        new LinearRow(axis.getFirst().startValue(), times.addOrGet(lengths)));
            }
            return new PackedKeyframes(rows.addOrGet(axis.toArray(EMPTY)), ends, null);
        }

        private boolean canPack(List<Keyframe<MathValue>> axis, int i) {
            var key = axis.get(i);
            return key.easingType() == EasingType.LINEAR && !repeated.contains(key)
                    && (i == 0 || axis.get(i - 1).endValue() == key.startValue());
        }
    }

    @SuppressWarnings("unchecked") // All expanded entries originate from List<Keyframe<MathValue>>.
    private Keyframe<MathValue> key(int i) {
        return (Keyframe<MathValue>) keys[i];
    }

    // Only constant endpoints reach the indexed lookup. GeckoLib 4.9.5 applies
    // axis signs and degree conversion exclusively to nonconstant expressions.
    // Keep the temporary location local even when the final point enters a queue.
    public AnimationPoint point(double tick) {
        var location = locate(tick);
        if (location == null) return null;
        var k = location.keyframe();
        return new AnimationPoint(k, location.startTick(), k.length(), k.startValue().get(), k.endValue().get());
    }

    // Match AnimationController's strict end > tick and its exact order of subtraction.
    // Repeated end times (zero-length keys) are legal. Never interpolate the timestamps.
    public KeyframeLocation<Keyframe<MathValue>> locate(double tick) {
        Object current = state;
        if (current instanceof LinearRow) expand();
        else if (current != null) return null;
        return lookup(tick);
    }

    // A nonempty row and at most (size - 1) / STEP checkpoints guarantee a first key.
    // Keep a single result construction so HotSpot can eliminate the temporary location.
    private KeyframeLocation<Keyframe<MathValue>> lookup(double tick) {
        int low = 0, high = ends == null ? 0 : ends.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (ends[mid] > tick) high = mid;
            else low = mid + 1;
        }
        double end = low == 0 ? 0 : ends[low - 1];
        int i = low * STEP;
        Keyframe<MathValue> selected;
        do {
            selected = key(i);
            end += selected.length();
            if (end > tick) {
                tick -= end - selected.length();
                break;
            }
        } while (++i < keys.length);
        return new KeyframeLocation<>(selected, tick);
    }

    @Override public int size() {
        return state instanceof ObjectArrayList<?> edits ? edits.size() : keys.length;
    }

    @Override public Keyframe<MathValue> get(int i) {
        Object current = state;
        if (current instanceof LinearRow) expand();
        else if (current != null) return edit().get(i);
        return key(i);
    }

    // AbstractObjectList routes iterator, sublist and bulk edits through these primitives.
    // The first edit detaches this axis and disables indexed lookup for its lifetime.
    @SuppressWarnings("unchecked") // Only this method publishes the editable list.
    private ObjectArrayList<Keyframe<MathValue>> edit() {
        if (state instanceof ObjectArrayList<?> edits) return (ObjectArrayList<Keyframe<MathValue>>) edits;
        if (state instanceof LinearRow) expand();
        var copy = new ObjectArrayList<Keyframe<MathValue>>(keys.length);
        for (int i = 0; i < keys.length; i++) copy.add(key(i));
        state = copy;
        keys = null;
        ends = null;
        return copy;
    }

    @Override public Keyframe<MathValue> set(int i, Keyframe<MathValue> k) { return edit().set(i, k); }
    @Override public void add(int i, Keyframe<MathValue> k) { edit().add(i, k); }
    @Override public Keyframe<MathValue> remove(int i) { return edit().remove(i); }
}
