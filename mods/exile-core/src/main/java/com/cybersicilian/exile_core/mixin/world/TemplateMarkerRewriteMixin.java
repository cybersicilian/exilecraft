package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.rewrite.StructureRewrites;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A template piece's data markers set blocks after the template is placed (Twilight Forest's Lich Tower:
 * {@code putBrewingStand}, {@code putWaterCauldron}; #2462), so neither {@link StructureRewriteMixin} (templates) nor
 * {@link StructurePieceRewriteMixin} (code pieces' placeBlock) sees them. After each marker is handled, the blocks at
 * and around it (one block every way, inside the piece's box) pass {@link StructureRewrites#rewriteOne}, which only
 * changes what the table names: a vanilla station becomes the pack's. Vanilla's own target, so no compile dependency
 * on the mod; a piece that overrides {@code postProcess} without calling up is not covered.
 */
@Mixin(TemplateStructurePiece.class)
public abstract class TemplateMarkerRewriteMixin {
    @WrapOperation(method = "postProcess", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/TemplateStructurePiece;handleDataMarker(Ljava/lang/String;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/structure/BoundingBox;)V"))
    private void exileCore$rewriteMarker(TemplateStructurePiece piece, String label, BlockPos pos, ServerLevelAccessor level,
                                         RandomSource random, BoundingBox box, Operation<Void> original) {
        original.call(piece, label, pos, level, random, box);
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (!box.isInside(p)) continue;
            BlockState was = level.getBlockState(p);
            BlockState now = StructureRewrites.rewriteOne(was);
            if (now != was) level.setBlock(p, now, 2);
        }
    }
}
