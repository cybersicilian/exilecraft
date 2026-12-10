package com.cybersicilian.exile.compat.mixin.sable;

import com.cybersicilian.exile_core.paint.PaintCarry;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Exile Core's paint moves with blocks Sable moves (#1597, docs/dyes.md § Paint). Every move into or out of a
 * sub-level (Sable's assembly and splits, Aeronautics' and Simulated's assembly and disassembly) goes through
 * {@code SubLevelAssemblyHelper.moveBlocks}, which sets each block at its new place and then clears the old one, so the
 * paint is cleared there with it. The paint is picked up before any block moves and put back on each block where it
 * arrived. A sub-level's blocks are real chunks of the level (its plot), so the paint is kept, saved and drawn there
 * as in any chunk; {@code SubLevelAttachmentSyncMixin} sends it to players who start tracking the sub-level.
 */
@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
abstract class SablePaintMoveMixin {
    @Inject(method = "moveBlocks", at = @At("HEAD"))
    private static void exile$pickUpPaint(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform, Iterable<BlockPos> blocks,
                                          CallbackInfo ci, @Share("paint") LocalRef<Long2IntMap> paint) {
        Long2IntOpenHashMap picked = new Long2IntOpenHashMap();
        for (BlockPos pos : blocks) PaintCarry.pickUp(level, pos, pos, picked);
        paint.set(picked);
    }

    @Inject(method = "moveBlocks", at = @At("RETURN"))
    private static void exile$putDownPaint(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform, Iterable<BlockPos> blocks,
                                           CallbackInfo ci, @Share("paint") LocalRef<Long2IntMap> paint) {
        Long2IntMap picked = paint.get();
        if (picked == null || picked.isEmpty()) return;
        ServerLevel to = transform.getLevel();
        for (Long2IntMap.Entry e : picked.long2IntEntrySet()) {
            BlockPos at = transform.apply(BlockPos.of(e.getLongKey()));
            if (!to.getBlockState(at).isAir()) PaintCarry.putDown(to, at, e.getIntValue());
        }
    }
}
