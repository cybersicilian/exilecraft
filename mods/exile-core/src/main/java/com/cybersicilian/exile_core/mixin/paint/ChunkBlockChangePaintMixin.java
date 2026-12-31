package com.cybersicilian.exile_core.mixin.paint;

import com.cybersicilian.exile_core.house.ChunkStamps;
import com.cybersicilian.exile_core.house.RoomWeathering;
import com.cybersicilian.exile_core.paint.Paints;
import com.cybersicilian.exile_core.food.campfire.Flues;
import com.cybersicilian.exile_core.storage.Bookcases;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Paint leaves a block that becomes another block (#1555): every change of a placed block goes through
 * {@code LevelChunk.setBlockState}, and the section write there hands back the state it replaced. Breaking, replacing,
 * explosions, fluids, pistons and contraptions all pass here; {@link Paints#blockChanged} keeps paint through a state
 * change and a piston's move. Server only; a chunk with no paint costs one attachment lookup. The same change stamps
 * its chunk for the room and house scan caches ({@link ChunkStamps}, #3419).
 */
@Mixin(LevelChunk.class)
abstract class ChunkBlockChangePaintMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method="setBlockState",at=@At("HEAD"),cancellable=true)
    private void exile$dryStone(BlockPos pos, BlockState now, boolean moved,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<BlockState> ci) {
        if(com.cybersicilian.exile_core.skills.BuiltWork.rejects((LevelChunk)(Object)this,pos,now))
            ci.setReturnValue(null);
    }

    @ModifyExpressionValue(method = "setBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/"
            + "LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState exile$unpaint(BlockState was, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) BlockState now) {
        if (was != now) {
            LevelChunk chunk = (LevelChunk) (Object) this;
            Paints.blockChanged(chunk, pos, was, now);
            if (!chunk.getLevel().isClientSide() && (Flues.lit(was) && !Flues.lit(now)
                    || was.getBlock() != now.getBlock() && (was.hasBlockEntity() || Flues.lit(was))))
                Flues.set(chunk, pos, false);
            if (was.getBlock() != now.getBlock() && !chunk.getLevel().isClientSide()) {
                if (was.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock)
                    com.cybersicilian.exile_core.crime.FireSpread.removed(chunk, pos);
                if (was.is(net.minecraft.world.level.block.Blocks.TNT))
                    com.cybersicilian.exile_core.skills.ChargeMarks.removed(chunk, pos);
                com.cybersicilian.exile_core.skills.BuiltWork.changed(chunk,pos,was,now);
                RoomWeathering.clear(chunk, pos);
                if (!was.isAir()) Bookcases.release(chunk, pos);
            }
            // Crop growth and replanting often use client-only updates. Observe the section write,
            // including fertilizer and changes with no neighbour notification.
            if (was.getBlock() instanceof net.minecraft.world.level.block.CropBlock
                    || now.getBlock() instanceof net.minecraft.world.level.block.CropBlock)
                com.cybersicilian.exile_core.compat.ars.runes.CropSignals.changed(chunk, pos, was, now);
            ChunkStamps.mark(chunk, pos, was, now);   // room and house caches (#3419)
        }
        return was;
    }
}
