package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.structure.PieceStages;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Every structure piece's blocks, after its own processors, pass through the registered piece stages over one piece
 * view ({@link PieceStages}: the pack's rewrites, then Exile Wilderness's decor motifs; #1869). A return-value
 * modifier, not a cancelling inject, so other mods' hooks on the same return still run.
 */
@Mixin(value = StructureTemplate.class, priority = 900)
public abstract class StructureRewriteMixin {
    @ModifyReturnValue(method = "processBlockInfos(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;"
            + "Ljava/util/List;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;)Ljava/util/List;",
            at = @At("RETURN"))
    private static List<StructureTemplate.StructureBlockInfo> exileCore$rewrite(
            List<StructureTemplate.StructureBlockInfo> infos, ServerLevelAccessor level,
            BlockPos offset, BlockPos pos, StructurePlaceSettings settings,
            List<StructureTemplate.StructureBlockInfo> unprocessed, @Nullable StructureTemplate template) {
        return PieceStages.run(level, infos, settings, template);
    }
}
