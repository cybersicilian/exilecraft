package com.cybersicilian.exile.compat.mixin;

import com.cybersicilian.exile.compat.SubLevelTracking;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Immersive Portals decides who sees an entity from the entity's chunk ({@code ip_updateEntityTrackingStatus}, merged
 * into {@code ChunkMap.TrackedEntity} by its {@code MixinTrackedEntity}). For an entity on a Sable sub-level, use the
 * chunk it appears in. Priority above Immersive Portals' 1000 so its method is already merged.
 */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity", priority = 1500)
abstract class SableTrackingPortalMixin {
    @WrapOperation(
            method = "ip_updateEntityTrackingStatus",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;chunkPosition()Lnet/minecraft/world/level/ChunkPos;"))
    private ChunkPos exile_compat$subLevelChunk(Entity entity, Operation<ChunkPos> original) {
        return SubLevelTracking.trackingChunk(entity, original.call(entity));
    }
}
