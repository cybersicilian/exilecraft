package com.cybersicilian.exile_core.mixin.compat.iris;

import com.cybersicilian.exile.rules.sky.Dir;
import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.sky.client.ClientSky;
import com.cybersicilian.exile_core.sky.client.SkyMist;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.irisshaders.iris.uniforms.CelestialUniforms;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shader packs see the globe's sky (docs/sky.md): Iris's sun and moon positions (and so its shadow light) come from
 * the camera's sky frame, with the sun path's real tilt instead of the pack's {@code sunPathRotation}. The moon slot
 * stays opposite the sun, as packs expect of it. Three more uniforms carry the frame itself in world axes
 * ({@code exileSkyX}, {@code exileSkyY}, {@code exileSkyZ}) and the celestial pole ({@code exileNorthPole}), so a pack
 * can wheel its own stars; they are zero where the sky is vanilla's. {@code exileMist} is the ground mist's thickness and
 * the height of its top ({@link SkyMist}, #1784). {@code exileStarsHome} is 1 once the Hollow Star has fallen and the
 * stars are home ({@code sky/StarsHome}, #3200), else 0. {@code exileFogFar} is where the fog has to end, in blocks
 * measured level, so chunks load inside it ({@code progress/client/FogCover}); 0 while the view is open.
 */
@Mixin(value = CelestialUniforms.class, remap = false)
abstract class CelestialUniformsSkyMixin {
    @Inject(method = "getCelestialPosition", at = @At("HEAD"), cancellable = true)
    private void exile$inView(float y, CallbackInfoReturnable<Vector4f> cir) {
        Sky.View v = exile$view();
        if (v == null) return;
        Dir d = v.sky().apply(0, y, 0);
        Matrix4f view = new Matrix4f(CapturedRenderingState.INSTANCE.getGbufferModelView());
        cir.setReturnValue(view.transform(new Vector4f((float) d.x(), (float) d.y(), (float) d.z(), 0)));
    }

    @Inject(method = "getCelestialPositionInWorldSpace", at = @At("HEAD"), cancellable = true)
    private void exile$inWorld(float y, CallbackInfoReturnable<Vector4f> cir) {
        Sky.View v = exile$view();
        if (v == null) return;
        Dir d = v.sky().apply(0, y, 0);
        cir.setReturnValue(new Vector4f((float) d.x(), (float) d.y(), (float) d.z(), 0));
    }

    @Inject(method = "addCelestialUniforms", at = @At("TAIL"))
    private void exile$frameUniforms(UniformHolder uniforms, CallbackInfo ci) {
        uniforms.uniform3f(UniformUpdateFrequency.PER_FRAME, "exileSkyX", () -> exile$axis(1, 0, 0))
                .uniform3f(UniformUpdateFrequency.PER_FRAME, "exileSkyY", () -> exile$axis(0, 1, 0))
                .uniform3f(UniformUpdateFrequency.PER_FRAME, "exileSkyZ", () -> exile$axis(0, 0, 1))
                .uniform3f(UniformUpdateFrequency.PER_FRAME, "exileNorthPole", () -> {
                    Sky.View v = exile$view();
                    return v == null || LocalSky.frame(Minecraft.getInstance().level) == null ? new Vector3f()
                            : new Vector3f((float) v.pole().x(), (float) v.pole().y(), (float) v.pole().z());
                })
                .uniform2f(UniformUpdateFrequency.PER_FRAME, "exileMist", () -> new Vector2f(SkyMist.strength(), SkyMist.top()))
                // Where the fog must end so chunks load inside it, in blocks; 0 while the view is open (FogCover).
                .uniform1f(UniformUpdateFrequency.PER_FRAME, "exileFogFar",
                        () -> com.cybersicilian.exile_core.progress.client.FogCover.uniform())
                .uniform2f(UniformUpdateFrequency.PER_FRAME, "exileActFog", () -> {
                    float end = com.cybersicilian.exile_core.progress.client.ActFogClient.shaderActEdge();
                    float view = Minecraft.getInstance().gameRenderer.getRenderDistance();
                    return new Vector2f(Math.max(view, end * 0.85F), end);
                })
                .uniform1f(UniformUpdateFrequency.PER_FRAME, "exileStarsHome",
                        () -> com.cybersicilian.exile_core.sky.StarsHome.amount()); // the Hollow Star fell: a full sky (#3200)
    }

    private static Vector3f exile$axis(double x, double y, double z) {
        Sky.View v = exile$view();
        if (v == null) return new Vector3f();
        Dir d = v.sky().apply(x, y, z);
        return new Vector3f((float) d.x(), (float) d.y(), (float) d.z());
    }

    private static Sky.@Nullable View exile$view() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : ClientSky.view(mc.level);
    }
}
