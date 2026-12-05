package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.rewrite.StructureRewrites;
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
 * Every structure piece's blocks, after its own processors, pass through the pack's rewrites ({@link StructureRewrites}).
 * A return-value modifier, not a cancelling inject, so other hooks on the same return (Exile Wilderness's decor
 * motifs) still run; priority 900 applies it first, so they read the pack's blocks.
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
        return StructureRewrites.rewrite(level, infos, settings);
    }
}
