package com.cybersicilian.exile_core.mixin.sky;

import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile_core.sky.client.ClientSky;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/**
 * Vanilla's sky drawn as the camera sees it on the globe ({@link ClientSky}, docs/sky.md): the sun, moon and stars
 * turn by the place's sky frame instead of {@code rotY(-90) rotX(timeOfDay)} (which also drops a shader's sun-path
 * tilt, since the frame carries the real one); the moon stands at its own place with its lit limb toward the sun; the
 * sunrise glow opens under the sun wherever it rises. Mods that size or retexture the moon keep doing so.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererSkyMixin {
    @Shadow
    private @Nullable ClientLevel level;

    @Unique
    private Sky.@Nullable View exile$sky;

    @Unique
    private @Nullable Matrix4f exile$moon;

    /** The sky frame replaces the celestial turn (vanilla's rotX, after its rotY and any shader tilt). */
    @WrapOperation(method = "renderSky",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V", ordinal = 1),
            slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"),
                    to = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;SUN_LOCATION:Lnet/minecraft/resources/ResourceLocation;")))
    private void exile$skyFrame(PoseStack stack, Quaternionf turn, Operation<Void> mul, @Local(argsOnly = true, ordinal = 0) Matrix4f frustum) {
        Sky.View v = level == null ? null : ClientSky.view(level);
        exile$sky = v;
        exile$moon = null;
        if (v == null) {
            mul.call(stack, turn);
            return;
        }
        PoseStack.Pose last = stack.last();
        last.pose().set(frustum).rotate(ClientSky.quaternion(v.sky()));
        last.normal().set(last.pose()).invert().transpose();
        exile$moon = ClientSky.moonInSky(v, level.getMoonPhase());
    }

    /** The moon's corners, turned from the sky's -y to the moon's place. */
    @WrapOperation(method = "renderSky",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;addVertex(Lorg/joml/Matrix4f;FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"),
            slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;MOON_LOCATION:Lnet/minecraft/resources/ResourceLocation;"),
                    to = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getStarBrightness(F)F")))
    private VertexConsumer exile$moonPlace(BufferBuilder buffer, Matrix4f pose, float x, float y, float z, Operation<VertexConsumer> add) {
        if (ClientSky.moonHidden.getAsBoolean()) return add.call(buffer,pose,0F,0F,0F);
        return add.call(buffer, exile$moon == null ? pose : new Matrix4f(pose).mul(exile$moon), x, y, z);
    }

    /** The sunrise glow is drawn on its sunset side (vanilla's -x) and turned under the sun. */
    @ModifyExpressionValue(method = "renderSky",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSunAngle(F)F"))
    private float exile$fanSide(float angle) {
        return level != null && ClientSky.view(level) != null ? 0.0F : angle;
    }

    @WrapOperation(method = "renderSky",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V", ordinal = 0),
            slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/DimensionSpecialEffects;getSunriseColor(FF)[F")))
    private void exile$fanUnderTheSun(PoseStack stack, Quaternionf turn, Operation<Void> mul) {
        Sky.View v = level == null ? null : ClientSky.view(level);
        if (v != null) stack.mulPose(Axis.YP.rotation(ClientSky.fanTurn(v)));
        mul.call(stack, turn);
    }
}
