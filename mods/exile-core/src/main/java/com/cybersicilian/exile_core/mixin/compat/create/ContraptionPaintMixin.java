package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.paint.PaintCarry;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A Create contraption carries its blocks' paint (#1555): picked up as each block is taken into it, kept by local
 * position in its data (saved, and sent to clients in its spawn data, where its render copy draws it:
 * {@code ClientContraptionPaintMixin}), and put back on each block it sets down again in the level.
 */
@Mixin(value = Contraption.class, remap = false)
abstract class ContraptionPaintMixin implements PaintCarry.Carrier {
    @Shadow public BlockPos anchor;
    @Shadow protected Map<BlockPos, StructureBlockInfo> blocks;
    @Unique private final Long2IntOpenHashMap exile$paint = new Long2IntOpenHashMap();

    @Override
    public Long2IntMap exile$paint() { return exile$paint; }

    @Inject(method = "addBlock", at = @At("HEAD"))
    private void exile$pickUp(Level level, BlockPos pos, Pair<StructureBlockInfo, BlockEntity> capture, CallbackInfo ci) {
        PaintCarry.pickUp(level, pos, pos.subtract(anchor), exile$paint);
    }

    @ModifyReturnValue(method = "writeNBT", at = @At("RETURN"))
    private CompoundTag exile$write(CompoundTag tag) {
        PaintCarry.write(exile$paint, tag);
        return tag;
    }

    @Inject(method = "readNBT", at = @At("TAIL"))
    private void exile$read(Level level, CompoundTag tag, boolean spawnData, CallbackInfo ci) {
        PaintCarry.read(tag, exile$paint);
    }

    @Inject(method = "addBlocksToWorld", at = @At("TAIL"))
    private void exile$putDown(Level level, StructureTransform transform, CallbackInfo ci) {
        for (Long2IntMap.Entry e : exile$paint.long2IntEntrySet()) {
            BlockPos local = BlockPos.of(e.getLongKey());
            StructureBlockInfo block = blocks.get(local);
            BlockPos at = transform.apply(local);
            if (block != null && level.getBlockState(at).is(block.state().getBlock())) PaintCarry.putDown(level, at, e.getIntValue());
        }
    }
}
