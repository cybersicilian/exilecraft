package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A schematicannon's first work is its first block fired (#1378, {@link MachineRuns#worked}). */
@Mixin(value = SchematicannonBlockEntity.class, remap = false)
abstract class SchematicannonFirstWorkMixin {
    @Unique private boolean exile$worked;

    @Inject(method = "launchBlockOrBelt", at = @At("HEAD"))
    private void exile$firstWork(BlockPos target, ItemStack icon, BlockState state, BlockEntity data, CallbackInfo ci) {
        if (!exile$worked) exile$worked = MachineRuns.worked((BlockEntity) (Object) this);
    }
}
