package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.rewrite.StructureRewrites;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Code-built structure pieces (YUNG's mineshaft rooms, Twilight Forest's Dark Tower and Knight Stronghold, vanilla's
 * swamp hut) place their blocks one by one through {@link StructurePiece#placeBlock}, never through a template, so
 * {@link StructureRewriteMixin} misses them. Each block they place passes {@link StructureRewrites#rewriteOne}: the
 * pack's swaps and plain station rules (docs/plans/multiblock-upgrades.md). No stamps here: a code piece gives no
 * building to fit a multiblock into.
 */
@Mixin(StructurePiece.class)
public abstract class StructurePieceRewriteMixin {
    @ModifyVariable(method = "placeBlock", at = @At("HEAD"), argsOnly = true)
    private BlockState exileCore$rewrite(BlockState state) {
        return StructureRewrites.rewriteOne(state);
    }
}
