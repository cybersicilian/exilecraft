package com.cybersicilian.exile_core.client.optional;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.doubles.DoubleArrays;
import it.unimi.dsi.fastutil.objects.AbstractObjectList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.List;
import java.util.RandomAccess;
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

    private Keyframe<?>[] keys;
    private double[] ends;
    private ObjectArrayList<Keyframe<MathValue>> edits;

    private PackedKeyframes(Keyframe<?>[] keys, double[] ends) {
        this.keys = keys;
        this.ends = ends;
    }

    public static void compact(BakedAnimations file) {
        var pool = new Pool();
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
        final ObjectOpenHashSet<String> names = new ObjectOpenHashSet<>();
        final ObjectOpenCustomHashSet<Keyframe<?>[]> rows = new ObjectOpenCustomHashSet<>(IDENTITY);
        final ObjectOpenCustomHashSet<double[]> times = new ObjectOpenCustomHashSet<>(DoubleArrays.HASH_STRATEGY);

        KeyframeStack<Keyframe<MathValue>> stack(KeyframeStack<Keyframe<MathValue>> stack) {
            return new KeyframeStack<>(axis(stack.xKeyframes()), axis(stack.yKeyframes()), axis(stack.zKeyframes()));
        }

        List<Keyframe<MathValue>> axis(List<Keyframe<MathValue>> axis) {
            if (axis.getClass() != ObjectArrayList.class) return axis;
            if (axis.isEmpty()) return new EmptyAxis();
            double[] index = axis.size() < STEP * 3 ? null : new double[(axis.size() - 1) / STEP];
            double time = 0;
            for (int i = 0; i < axis.size(); i++) {
                var key = axis.get(i);
                if (!CompactAnimationKeys.supported(key)
                        || !(key.startValue() instanceof Constant) || !(key.endValue() instanceof Constant)
                        || key.length() < 0) return axis;
                time += key.length();
                if (!Double.isFinite(time)) return axis;
                if (index != null && (i + 1) % STEP == 0 && i + 1 < axis.size()) index[i / STEP] = time;
            }
            return new PackedKeyframes(rows.addOrGet(axis.toArray(EMPTY)), index == null ? null : times.addOrGet(index));
        }
    }

    // Match AnimationController's strict end > tick and its exact order of subtraction.
    // Repeated end times (zero-length keys) are legal. Never interpolate the timestamps.
    public KeyframeLocation<Keyframe<MathValue>> locate(double tick) {
        if (edits != null || keys.length == 0) return null;
        int low = 0, high = ends == null ? 0 : ends.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (ends[mid] > tick) high = mid;
            else low = mid + 1;
        }
        double end = low == 0 ? 0 : ends[low - 1];
        for (int i = low * STEP; i < keys.length; i++) {
            var k = get(i);
            end += k.length();
            if (end > tick) return new KeyframeLocation<>(k, tick - (end - k.length()));
        }
        return new KeyframeLocation<>(get(keys.length - 1), tick);
    }

    @Override public int size() { return edits == null ? keys.length : edits.size(); }

    @SuppressWarnings("unchecked") // Only populated from List<Keyframe<MathValue>>.
    @Override public Keyframe<MathValue> get(int i) {
        return edits == null ? (Keyframe<MathValue>) keys[i] : edits.get(i);
    }

    // AbstractObjectList routes iterator, sublist and bulk edits through these primitives.
    // The first edit detaches this axis and disables indexed lookup for its lifetime.
    private ObjectArrayList<Keyframe<MathValue>> edit() {
        if (edits == null) {
            var copy = new ObjectArrayList<Keyframe<MathValue>>(keys.length);
            for (int i = 0; i < keys.length; i++) copy.add(get(i));
            edits = copy;
            keys = null;
            ends = null;
        }
        return edits;
    }

    @Override public Keyframe<MathValue> set(int i, Keyframe<MathValue> k) { return edit().set(i, k); }
    @Override public void add(int i, Keyframe<MathValue> k) { edit().add(i, k); }
    @Override public Keyframe<MathValue> remove(int i) { return edit().remove(i); }
}
