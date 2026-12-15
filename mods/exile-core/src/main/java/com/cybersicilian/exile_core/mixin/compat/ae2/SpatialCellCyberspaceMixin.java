package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.api.implementations.items.ISpatialStorageCell;
import appeng.items.storage.SpatialStorageCellItem;
import appeng.spatial.SpatialStorageHelper;
import appeng.spatial.SpatialStoragePlot;
import com.cybersicilian.exile_core.compat.ae2.CyberSpatial;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A spatial cell's room goes to its owner's Cyberspace, not AE2's spatial dimension (#2375, #3485). AE2 19.2.20's
 * {@code doSpatialTransition} finds or allocates the cell's plot, takes AE2's spatial level and the plot's corner,
 * then swaps the pylons' volume with the plot's. Three points of it are taken: its head decides and may refuse
 * ({@link CyberSpatial#begin}), the plot's corner becomes its bay's, and the swap runs against Cyberspace with
 * players left in their own world. Each is {@code require = 1}: an AE2 update that moves them fails at load instead
 * of quietly sending builds to the cut dimension.
 */
@Mixin(value = SpatialStorageCellItem.class, remap = false)
abstract class SpatialCellCyberspaceMixin {
    @Inject(method = "doSpatialTransition", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$decide(ItemStack stack, ServerLevel level, BlockPos min, BlockPos max, int playerId,
                              CallbackInfoReturnable<Boolean> cir) {
        if (!CyberSpatial.begin((ISpatialStorageCell) this, stack, level, min, max, playerId)) cir.setReturnValue(false);
    }

    @WrapOperation(method = "doSpatialTransition", require = 1, at = @At(value = "INVOKE",
            target = "Lappeng/spatial/SpatialStoragePlot;getOrigin()Lnet/minecraft/core/BlockPos;"))
    private BlockPos exile$bay(SpatialStoragePlot plot, Operation<BlockPos> original,
                               @Local(argsOnly = true) ServerLevel level) {
        return CyberSpatial.origin(plot, level, original.call(plot));
    }

    @WrapOperation(method = "doSpatialTransition", require = 1, at = @At(value = "INVOKE",
            target = "Lappeng/spatial/SpatialStorageHelper;swapRegions(Lnet/minecraft/server/level/ServerLevel;IIILnet/minecraft/server/level/ServerLevel;IIIIII)V"))
    private void exile$swap(SpatialStorageHelper helper, ServerLevel from, int x, int y, int z, ServerLevel to,
                            int ox, int oy, int oz, int sx, int sy, int sz, Operation<Void> original) {
        ServerLevel target = CyberSpatial.target(to);
        List<ServerPlayer> standing = CyberSpatial.before(from, new AABB(x, y, z, x + sx, y + sy, z + sz),
                target, new AABB(ox, oy, oz, ox + sx, oy + sy, oz + sz));
        try {
            original.call(helper, from, x, y, z, target, ox, oy, oz, sx, sy, sz);
        } finally {
            CyberSpatial.after(standing);
        }
    }

    @Inject(method = "doSpatialTransition", at = @At("RETURN"))
    private void exile$end(ItemStack stack, ServerLevel level, BlockPos min, BlockPos max, int playerId,
                           CallbackInfoReturnable<Boolean> cir) {
        CyberSpatial.end();
    }
}
