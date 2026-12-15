package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.spatial.SpatialStorageHelper;
import com.cybersicilian.exile_core.compat.ae2.CyberSpatial;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Spatial IO does not carry players into or out of Cyberspace (#2375): AE2's {@code swapRegions} gathers the
 * entities of both volumes and moves them with the blocks; while a Cyberspace swap runs ({@link CyberSpatial#swapping})
 * the players are left out of both lists, so they stay in their own world. Cyberspace is entered by the jack or the
 * Virtual Machine only, and its return points stay true. Other entities go with the build as before.
 */
@Mixin(value = SpatialStorageHelper.class, remap = false)
abstract class SpatialSwapPlayersMixin {
    @WrapOperation(method = "swapRegions", require = 2, allow = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private <T extends Entity> List<T> exile$leavePlayers(ServerLevel level, Class<T> type, AABB box,
                                                          Operation<List<T>> original) {
        List<T> found = original.call(level, type, box);
        if (!CyberSpatial.swapping()) return found;
        List<T> carried = new ArrayList<>(found.size());
        for (T e : found) {
            if (CyberSpatial.carried(e)) carried.add(e);
        }
        return carried;
    }
}
