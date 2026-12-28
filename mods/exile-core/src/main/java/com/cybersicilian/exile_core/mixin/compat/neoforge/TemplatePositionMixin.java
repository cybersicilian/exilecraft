package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.budget.TemplatePositions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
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
}
