package com.cybersicilian.exile_core.client.optional;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Share the immutable, linear samples in a single audited animation file. */
public final class CompactAnimationKeys {
    private CompactAnimationKeys() {}

    @Nullable
    public static Resource bundled(ResourceManager manager, ResourceLocation id) {
        String namespace = id.getNamespace();
        // The pinned clients only read linear keys after baking. Audit easing argument
        // consumers before expanding this list. Preserve custom packs even in these namespaces.
        switch (namespace) {
            case "exile_frontier", "exile_core", "celestech", "superbwarfare", "neovitae", "ntgl",
                 "oritech", "irons_spellbooks", "mowziesmobs", "cgs", "terramity" -> {}
            default -> { return null; }
        }
        var origin = manager.getResource(id).orElse(null);
        return origin != null && origin.source() != null && ("mod/" + namespace).equals(origin.sourcePackId())
                ? origin : null;
    }

    // GeckoLib 4.9.5 Keyframe.equals compares hashes. Compare the duration bits and the loader's
    // canonical Constant objects directly so a collision can never change a pose or its timing.
    private static final Hash.Strategy<Keyframe<MathValue>> EXACT = new Hash.Strategy<>() {
        public int hashCode(Keyframe<MathValue> frame) {
            int hash = Double.hashCode(frame.length());
            hash = 31 * hash + System.identityHashCode(frame.startValue());
            return 31 * hash + System.identityHashCode(frame.endValue());
        }

        public boolean equals(Keyframe<MathValue> a, Keyframe<MathValue> b) {
            return a == b || a != null && b != null && a.startValue() == b.startValue()
                    && a.endValue() == b.endValue()
                    && Double.doubleToRawLongBits(a.length()) == Double.doubleToRawLongBits(b.length());
        }
    };

    public static void compact(BakedAnimations file) {
        // One local table per resource. Reloads and concurrent file loads cannot hold on to each other.
        var keys = new ObjectOpenCustomHashSet<>(EXACT);
        for (var animation : file.animations().values()) {
            for (var bone : animation.boneAnimations()) {
                share(bone.rotationKeyFrames(), keys);
                share(bone.positionKeyFrames(), keys);
                share(bone.scaleKeyFrames(), keys);
            }
        }
    }

    private static void share(KeyframeStack<Keyframe<MathValue>> stack, ObjectOpenCustomHashSet<Keyframe<MathValue>> keys) {
        share(stack.xKeyframes(), keys);
        share(stack.yKeyframes(), keys);
        share(stack.zKeyframes(), keys);
    }

    private static void share(List<Keyframe<MathValue>> axis, ObjectOpenCustomHashSet<Keyframe<MathValue>> keys) {
        if (!(axis instanceof ObjectArrayList<?> frames) || frames.isEmpty()) return;
        for (int i = 0; i < axis.size(); i++) {
            var frame = axis.get(i);
            if (frame.easingType() != EasingType.LINEAR || !frame.easingArgs().isEmpty()
                    || !(frame.startValue() instanceof Constant) || !(frame.endValue() instanceof Constant)) continue;
            var shared = keys.get(frame);
            if (shared == null) {
                // Do not share a mutable backing list between otherwise independent keyframes.
                shared = new Keyframe<>(frame.length(), frame.startValue(), frame.endValue(), EasingType.LINEAR, List.of());
                keys.add(shared);
            }
            axis.set(i, shared);
        }
        frames.trim();
    }
}
