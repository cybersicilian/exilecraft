package com.cybersicilian.exile_core.mixin.compat.geckolib;

import com.cybersicilian.exile_core.client.optional.PackedKeyframes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeLocation;
import software.bernie.geckolib.loading.math.MathValue;

/** Keep interpolation in GeckoLib 4.9.5. Sample only untouched constant tracks directly. */
@Mixin(value = AnimationController.class, remap = false)
abstract class IndexedPlaybackMixin {
    @WrapOperation(method = "getAnimationPointAtTick", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/animation/AnimationController;"
                    + "getCurrentKeyFrameLocation(Ljava/util/List;D)Lsoftware/bernie/geckolib/animation/keyframe/KeyframeLocation;"))
    private KeyframeLocation<Keyframe<MathValue>> exile$locate(AnimationController<?> owner,
            List<Keyframe<MathValue>> frames, double tick, Operation<KeyframeLocation<Keyframe<MathValue>>> original) {
        if (frames instanceof PackedKeyframes packed) {
            var location = packed.locate(tick);
            if (location != null) return location;
        }
        return original.call(owner, frames, tick);
    }

    @WrapOperation(method = "processCurrentAnimation", require = 0, allow = 9,
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/animation/AnimationController;"
                    + "getAnimationPointAtTick(Ljava/util/List;DZLnet/minecraft/core/Direction$Axis;)"
                    + "Lsoftware/bernie/geckolib/animation/keyframe/AnimationPoint;"))
    private AnimationPoint exile$sample(AnimationController<?> owner, List<Keyframe<MathValue>> frames,
            double tick, boolean rotation, Direction.Axis axis, Operation<AnimationPoint> original) {
        if (frames instanceof PackedKeyframes packed) {
            var point = packed.point(tick);
            if (point != null) return point;
        }
        return original.call(owner, frames, tick, rotation, axis);
    }
}
