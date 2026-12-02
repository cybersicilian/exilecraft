package com.cybersicilian.exile_core.mixin.sky;

import com.cybersicilian.exile.rules.sky.Dir;
import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.sky.client.ClientSky;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The sunrise and sunset tint in the fog comes from where the sun really is ({@link ClientSky}), not due east or west. */
@Mixin(FogRenderer.class)
public abstract class FogRendererSkyMixin {
    @WrapOperation(method = "setupColor", at = @At(value = "INVOKE", target = "Lorg/joml/Vector3f;dot(Lorg/joml/Vector3fc;)F"))
    private static float exile$towardTheSun(Vector3f look, Vector3fc side, Operation<Float> dot,
                                            @Local(argsOnly = true) ClientLevel level) {
        Sky.View v = ClientSky.view(level);
        if (v == null) return dot.call(look, side);
        Dir h = v.sun().horizontal();
        return dot.call(look, new Vector3f((float) h.x(), 0.0F, (float) h.z()));
    }
}
