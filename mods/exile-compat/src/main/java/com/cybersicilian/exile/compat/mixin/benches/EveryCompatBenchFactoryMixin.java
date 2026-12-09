package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.CompactBench;
import earth.terrarium.handcrafted.common.blocks.BenchBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.mehvahdjukaar.every_compat.modules.handcrafted.HandcraftedModule", remap = false)
abstract class EveryCompatBenchFactoryMixin {
    @Redirect(method = "lambda$new$7", at = @At(value = "NEW",
            target = "(Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)Learth/terrarium/handcrafted/common/blocks/BenchBlock;"))
    private static BenchBlock exile$compactBench(BlockBehaviour.Properties properties) {
        return new CompactBench(properties);
    }
}
