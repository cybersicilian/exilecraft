package com.cybersicilian.exile.compat.mixin.datafix;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Steam 'n' Rails runs its own data fixer over every tag vanilla upgrades, from version 0 when the tag carries no
 * {@code Railways_DataVersion}. Structure templates never carry one, so every template a structure loads during
 * worldgen took a second full fixer pass, for fixes that only rename and re-face Rails' own blocks in old saves (8% of
 * the worldgen workers in the 1 Dec perf tour). Templates are skipped; chunks, entities and the rest keep the pass.
 */
@Pseudo
@Mixin(targets = "com.railwayteam.railways.base.datafixerapi.DataFixesInternalsImpl", remap = false)
public abstract class RailwaysTemplateFixSkipMixin {
    @Inject(method = "updateWithAllFixers", remap = false, cancellable = true, at = @At("HEAD"))
    private void exile_compat$skipTemplates(DataFixTypes type, CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        if (type == DataFixTypes.STRUCTURE) cir.setReturnValue(tag);
    }
}
