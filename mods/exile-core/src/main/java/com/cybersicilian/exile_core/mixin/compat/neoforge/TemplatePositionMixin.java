package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.budget.TemplatePositions;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = StructureTemplate.class, remap = false)
abstract class TemplatePositionMixin {
    @Redirect(method = "loadPalette", require = 1, allow = 1,
            at = @At(value = "NEW", target = "(III)Lnet/minecraft/core/BlockPos;"))
    private BlockPos exile$templatePos(int x, int y, int z) {
        return TemplatePositions.get(x, y, z);
    }

    @Redirect(method = "loadPalette", require = 1, allow = 1,
            at = @At(value = "NEW", target = "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;"
                    + "Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate$StructureBlockInfo;"))
    private StructureBlockInfo exile$templateBlock(BlockPos pos, BlockState state, CompoundTag tag) {
        return TemplatePositions.block(pos, state, tag);
    }
}
