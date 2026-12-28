package com.cybersicilian.exile_core.client.optional;

import com.google.common.collect.ForwardingMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.jpountz.lz4.LZ4Factory;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Constant-only Frontier clips from the completed GeckoLib 4.9.5 bake. No resource reads on playback. */
public final class ColdClips extends ForwardingMap<String, Animation> {
    private record Part(String[] names, byte[] bytes, int length) {}
    private final Map<String, Animation> clips;
    private final Map<String, Part> pending = new Object2ObjectOpenHashMap<>();
    private List<Keyframe<MathValue>> frames;
    private MathValue[] constants;

    private ColdClips(Map<String, Animation> clips) { this.clips = clips; }

    // Make only the requested clip visible. Map views and edits need the entire ordinary, mutable map.
    @Override public synchronized Animation get(Object key) {
        var clip = clips.get(key);
        var part = pending.get(key);
        if (part != null) restore(clip, part);
        return clip;
    }
    @Override public synchronized int size() { return clips.size(); }
    @Override public synchronized boolean isEmpty() { return clips.isEmpty(); }
    @Override public synchronized boolean containsKey(Object key) { return clips.containsKey(key); }
    @Override protected synchronized Map<String, Animation> delegate() {
        if (!pending.isEmpty()) for (var key : clips.keySet()) get(key);
        return clips;
    }

    private void restore(Animation clip, Part part) {
        var raw = LZ4Factory.safeInstance().safeDecompressor().decompress(part.bytes, part.length);
        var in = ByteBuffer.wrap(raw);
        var bones = clip.boneAnimations();
        for (int i = 0; i < bones.length; i++)
            bones[i] = new BoneAnimation(part.names[i], read(in), read(in), read(in));
        pending.remove(clip.name());
        if (pending.isEmpty()) {
            frames = null;
            constants = null;
        }
    }

    public static BakedAnimations pack(BakedAnimations source) {
        if (!(source.animations() instanceof Object2ObjectOpenHashMap<String, Animation> loaded)
                || loaded.getClass() != Object2ObjectOpenHashMap.class || loaded.isEmpty()) return source;
        int bones = 0, count = 0;
        for (var clip : loaded.values()) {
            if (clip == null || clip.boneAnimations().length > 4096 - bones) return source;
            bones += clip.boneAnimations().length;
            for (var bone : clip.boneAnimations()) {
                for (var stack : List.of(bone.rotationKeyFrames(), bone.positionKeyFrames(), bone.scaleKeyFrames())) {
                    count += stack.xKeyframes().size() + stack.yKeyframes().size() + stack.zKeyframes().size();
                    if (count > 90000) return source;
                }
            }
        }
        if (count < 1024) return source;
        var cold = new ColdClips(loaded.clone());
        var out = ByteBuffer.allocate(36 * bones + 20 * count);
        var ids = new Reference2IntOpenHashMap<Keyframe<MathValue>>();
        var index = new Reference2IntOpenHashMap<MathValue>();
        var constants = new ArrayList<MathValue>();
        var seen = new int[count + 1];
        int part = 0;
        // Negative ID defines a frame the first time it occurs in each clip. Later uses only need its ID.
        for (var entry : cold.clips.entrySet()) {
            var clip = entry.getValue();
            if (!clip.name().equals(entry.getKey())) return source;
            var rows = clip.boneAnimations();
            var names = new String[rows.length];
            out.clear();
            part++;
            for (int i = 0; i < rows.length; i++) {
                var bone = rows[i];
                names[i] = bone.boneName();
                for (var stack : List.of(bone.rotationKeyFrames(), bone.positionKeyFrames(), bone.scaleKeyFrames())) {
                    for (var axis : List.of(stack.xKeyframes(), stack.yKeyframes(), stack.zKeyframes())) {
                        if (axis.getClass() != ObjectArrayList.class) return source;
                        out.putInt(axis.size());
                        for (var frame : axis) {
                            int id = ids.getInt(frame);
                            if (id == 0) ids.put(frame, id = ids.size() + 1);
                            if (seen[id] == part) {
                                out.putInt(id);
                                continue;
                            }
                            if (frame.easingType() != EasingType.LINEAR || !frame.easingArgs().isEmpty()
                                    || !(frame.startValue() instanceof Constant) || !(frame.endValue() instanceof Constant))
                                return source;
                            seen[id] = part;
                            out.putInt(-id);
                            out.putLong(Double.doubleToRawLongBits(frame.length()));
                            out.putInt(index(frame.startValue(), index, constants));
                            out.putInt(index(frame.endValue(), index, constants));
                        }
                    }
                }
            }
            if (rows.length == 0) continue;
            var bytes = LZ4Factory.safeInstance().fastCompressor().compress(out.array(), 0, out.position());
            cold.pending.put(entry.getKey(), new Part(names, bytes, out.position()));
            entry.setValue(new Animation(clip.name(), clip.length(), clip.loopType(), new BoneAnimation[rows.length],
                    clip.keyFrames()));
        }
        var pool = new ObjectArrayList<Keyframe<MathValue>>(ids.size() + 1);
        pool.size(ids.size() + 1);
        cold.frames = pool;
        cold.constants = constants.toArray(MathValue[]::new);
        return new BakedAnimations(cold);
    }

    private static int index(MathValue value, Reference2IntOpenHashMap<MathValue> index, List<MathValue> constants) {
        int id = index.getInt(value);
        if (id == 0) {
            constants.add(value);
            index.put(value, id = constants.size());
        }
        return id - 1;
    }

    private KeyframeStack<Keyframe<MathValue>> read(ByteBuffer in) {
        return new KeyframeStack<>(axis(in), axis(in), axis(in));
    }

    private List<Keyframe<MathValue>> axis(ByteBuffer in) {
        int length = in.getInt();
        var result = new ObjectArrayList<Keyframe<MathValue>>(length);
        for (int i = 0; i < length; i++) {
            int id = in.getInt();
            if (id < 0) {
                id = -id;
                double time = Double.longBitsToDouble(in.getLong());
                var a = constants[in.getInt()];
                var b = constants[in.getInt()];
                if (frames.get(id) == null) frames.set(id, new Keyframe<>(time, a, b, EasingType.LINEAR, List.of()));
            }
            result.add(frames.get(id));
        }
        return result;
    }
}
