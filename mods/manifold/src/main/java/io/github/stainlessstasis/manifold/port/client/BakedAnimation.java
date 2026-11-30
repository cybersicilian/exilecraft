package io.github.stainlessstasis.manifold.port.client;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 1.21.1 port (FORK.md): 26.1's {@code KeyframeAnimation} ({@code AnimationDefinition.bake(root)}). 1.21.1 only
 * animates a {@code HierarchicalModel}; this does the same over a bare root part, with bones resolved once.
 * The keyframe sampling is 1.21.1's {@code KeyframeAnimations.animate}.
 */
public final class BakedAnimation {
    private record Bone(ModelPart part, List<AnimationChannel> channels) {}

    private final AnimationDefinition definition;
    private final List<Bone> bones = new ArrayList<>();
    private final Vector3f scratch = new Vector3f();

    private BakedAnimation(AnimationDefinition definition, ModelPart root) {
        this.definition = definition;
        for (Map.Entry<String, List<AnimationChannel>> entry : definition.boneAnimations().entrySet()) {
            descendant(root, entry.getKey()).ifPresent(part -> bones.add(new Bone(part, entry.getValue())));
        }
    }

    public static BakedAnimation bake(AnimationDefinition definition, ModelPart root) {
        return new BakedAnimation(definition, root);
    }

    public void apply(AnimationState state, float ageInTicks) {
        apply(state, ageInTicks, 1f);
    }

    public void apply(AnimationState state, float ageInTicks, float speed) {
        state.updateTime(ageInTicks, speed);
        state.ifStarted(started -> applyAt(started.getAccumulatedTime(), 1f));
    }

    public void applyAt(long accumulatedMillis, float scale) {
        float seconds = accumulatedMillis / 1000f;
        if (definition.looping()) seconds %= definition.lengthInSeconds();
        for (Bone bone : bones) {
            for (AnimationChannel channel : bone.channels()) {
                Keyframe[] keyframes = channel.keyframes();
                final float time = seconds;
                int from = Math.max(0, Mth.binarySearch(0, keyframes.length, index -> time <= keyframes[index].timestamp()) - 1);
                int to = Math.min(keyframes.length - 1, from + 1);
                float sinceFrom = time - keyframes[from].timestamp();
                float alpha = to != from
                        ? Mth.clamp(sinceFrom / (keyframes[to].timestamp() - keyframes[from].timestamp()), 0f, 1f)
                        : 0f;
                keyframes[to].interpolation().apply(scratch, alpha, keyframes, from, to, scale);
                channel.target().apply(bone.part(), scratch);
            }
        }
    }

    private static Optional<ModelPart> descendant(ModelPart root, String name) {
        if (root.hasChild(name)) return Optional.of(root.getChild(name));
        return root.getAllParts().filter(part -> part.hasChild(name)).findFirst().map(part -> part.getChild(name));
    }
}
