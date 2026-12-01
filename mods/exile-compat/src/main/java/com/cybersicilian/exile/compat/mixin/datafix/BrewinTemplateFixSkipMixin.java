package com.cybersicilian.exile.compat.mixin.datafix;

import com.mojang.serialization.Dynamic;
import net.minecraft.util.datafix.DataFixTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Brewin' and Chewin' runs its own data fixer over everything vanilla upgrades, from version 0 when the data carries no
 * {@code brewinandchewin:data_version}. Structure templates never carry one, so each template loaded during worldgen
 * took a second full fixer pass for renames of its own old blocks (7% of the worldgen workers in the 1 Dec perf tour).
 * Templates are skipped, as for Steam 'n' Rails ({@link RailwaysTemplateFixSkipMixin}); world data keeps the pass.
 */
@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.common.utility.dfu.BnCDataFixer", remap = false)
public abstract class BrewinTemplateFixSkipMixin {
    @Inject(method = "updateWithFixers", remap = false, cancellable = true, at = @At("HEAD"))
    private <T> void exile_compat$skipTemplates(DataFixTypes type, Dynamic<T> data, CallbackInfoReturnable<Dynamic<T>> cir) {
        if (type == DataFixTypes.STRUCTURE) cir.setReturnValue(data);
    }
}
