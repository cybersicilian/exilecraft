package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.LegacyBenchColors;
import earth.terrarium.handcrafted.common.blocks.base.properties.OptionalColorProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "tschipp.carryon.common.carry.CarryOnData", remap = false)
abstract class BenchCarryOnMixin {
    @Shadow private CompoundTag nbt;

    @Inject(method = "getBlock", at = @At("HEAD"))
    private void exile$migrateBench(CallbackInfoReturnable<BlockState> output) {
        CompoundTag state = nbt.getCompound("block");
        OptionalColorProperty dye = LegacyBenchColors.legacyColor(state);
        if (dye == null) return;
        if (dye != OptionalColorProperty.NONE) {
            if (nbt.contains("tile")) throw new IllegalArgumentException("Conflicting legacy carried bench data");
            nbt.put("tile", LegacyBenchColors.cushion(BlockPos.ZERO, dye));
        }
        LegacyBenchColors.compact(state, dye);
    }
}
