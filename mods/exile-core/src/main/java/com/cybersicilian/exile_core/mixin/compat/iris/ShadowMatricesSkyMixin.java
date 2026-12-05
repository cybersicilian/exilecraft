package com.cybersicilian.exile_core.mixin.compat.iris;

import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.sky.client.ClientSky;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.irisshaders.iris.shadows.ShadowMatrices;
import net.minecraft.client.Minecraft;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shadows fall from the globe's sun (docs/sky.md): Iris's shadow camera looks down the sky frame's sun (by night the
 * moon slot, opposite it) instead of its own {@code rotX(90) rotZ(-angle) rotX(sunPathRotation)}. That turn is
 * {@code rotX(90) rotY(-90)} after the inverse of vanilla's sky, so the same holds with the globe's sky frame.
 */
@Mixin(value = ShadowMatrices.class, remap = false)
abstract class ShadowMatricesSkyMixin {
    @Inject(method = "createBaselineModelViewMatrix", at = @At("TAIL"))
    private static void exile$alongTheSun(PoseStack target, float shadowAngle, float sunPathRotation, float a, float b,
                                          CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        Sky.View v = mc.level == null ? null : ClientSky.view(mc.level);
        if (v == null) return;
        Quaternionf light = LocalSky.quaternion(v.sky());
        if (v.sun().y() < 0) light.mul(Axis.XP.rotationDegrees(180));
        Quaternionf turn = Axis.XP.rotationDegrees(90).mul(Axis.YP.rotationDegrees(-90)).mul(light.conjugate());
        PoseStack.Pose last = target.last();
        last.pose().identity().rotate(turn);
        last.normal().identity().rotate(turn);
    }
}
