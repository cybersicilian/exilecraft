package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.LogStraps;
import java.util.List;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every structure piece's blocks, after its processors: rails laid on logs become log straps ({@link LogStraps}). */
@Mixin(StructureTemplate.class)
public abstract class LogStrapTemplateMixin {
    @Inject(method = "processBlockInfos(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;"
            + "Ljava/util/List;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true)
    private static void exileWilderness$strapLogs(CallbackInfoReturnable<List<StructureTemplate.StructureBlockInfo>> cir) {
        cir.setReturnValue(LogStraps.strap(cir.getReturnValue()));
    }
}
