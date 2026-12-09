package com.cybersicilian.exile.compat.mixin.cosmonautics;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The overworld's stars belong to the local sky (CelesTech's sky turned by the globe, docs/sky.md; #2490 M15, #1882).
 * Create Cosmonautics draws its whole universe (its stars, nebula and planets) after the sky every frame, also in the
 * overworld, where it took 11.2% of the render thread and drew a second set of stars over the first. Here it draws only
 * where space begins: off the overworld, or with the camera at or above the build limit, where a rocket climbs out.
 */
@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.client.SkyHandler", remap = false)
public abstract class GroundUniverseMixin {
    @WrapWithCondition(method = "onRenderLevelStage", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Ldev/devce/rocketnautics/client/DeepSpaceHandler;renderUniverseForLevel(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;Lcom/mojang/blaze3d/vertex/PoseStack;FFLnet/minecraft/client/Camera;)V"))
    private static boolean exile_compat$spaceOnly(Level level, Vec3 camera, PoseStack pose, float ticks, float partial, Camera view) {
        return !Level.OVERWORLD.equals(level.dimension()) || camera.y >= level.getMaxBuildHeight();
    }
}
