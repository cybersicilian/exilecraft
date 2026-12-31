package com.cybersicilian.exile.compat.mixin.filters;

import appeng.util.prioritylist.IPartitionList;
import com.cybersicilian.exile.compat.filters.BusSample;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"com.glodblock.github.extendedae.common.parts.PartTagExportBus",
        "com.glodblock.github.extendedae.common.parts.PartTagStorageBus",
        "com.glodblock.github.extendedae.common.parts.PartModExportBus",
        "com.glodblock.github.extendedae.common.parts.PartModStorageBus"}, remap = false)
public abstract class ExpressionBusMixin implements BusSample.Port {
    @Unique private final BusSample exile$rule = new BusSample();

    @Override public BusSample exile$sample() { return exile$rule; }

    @Inject(method = "createFilter", at = @At("HEAD"), cancellable = true)
    private void exile$partition(CallbackInfoReturnable<IPartitionList> result) {
        if (exile$rule.active()) result.setReturnValue(exile$rule.partition());
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"))
    private void exile$save(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        exile$rule.save(tag, registries);
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"))
    private void exile$load(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        exile$rule.load(tag, registries);
    }
}
