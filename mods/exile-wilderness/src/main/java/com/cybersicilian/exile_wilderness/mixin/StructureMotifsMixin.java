package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.motif.StructureMotifs;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Every structure piece's blocks, after its processors and before they are set: misused blocks become the decor they
 * stand for ({@link StructureMotifs}: railings, shutters, tables, seats, log straps, floors). A return-value modifier,
 * not a cancelling inject, so other hooks on the same return (Exile Core's structure rewrites, priority 900, run first)
 * chain with it instead of switching it off.
 */
@Mixin(StructureTemplate.class)
public abstract class StructureMotifsMixin {
    @ModifyReturnValue(method = "processBlockInfos(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;"
            + "Ljava/util/List;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;)Ljava/util/List;",
            at = @At("RETURN"))
    private static List<StructureTemplate.StructureBlockInfo> exileWilderness$motifs(
            List<StructureTemplate.StructureBlockInfo> infos, @Local(argsOnly = true) ServerLevelAccessor level,
            @Local(argsOnly = true) StructurePlaceSettings settings) {
        return StructureMotifs.apply(level, infos, settings);
    }
}
