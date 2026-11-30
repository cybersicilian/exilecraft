package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.killcam.client.KillCamClient;
import com.cybersicilian.exile_core.scene.client.CameraDirector;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While a kill cam ({@link KillCamClient}) or a scene ({@code scene/client/SceneClient}) has the view, the camera is
 * placed after vanilla has set it up: detached, so the player's own body is drawn, where {@link CameraDirector} says.
 * Nothing else about the frame changes.
 */
@Mixin(Camera.class)
abstract class KillCamCameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void exile$killCam(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse,
            float partialTick, CallbackInfo ci) {
        KillCamClient.Pose pose = CameraDirector.pose(level, partialTick);
        if (pose == null) return;
        this.detached = true;
        setRotation(pose.yaw(), pose.pitch());
        setPosition(pose.at());
    }
}
