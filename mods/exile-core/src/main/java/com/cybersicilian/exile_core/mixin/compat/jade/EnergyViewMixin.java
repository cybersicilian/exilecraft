package com.cybersicilian.exile_core.mixin.compat.jade;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import snownee.jade.api.view.EnergyView;

/** Retain Jade's native fill, visibility and override text. Both layouts can show current alone. */
@Mixin(value = EnergyView.class, remap = false)
abstract class EnergyViewMixin {
    @ModifyReturnValue(method = "read", at = @At("RETURN"))
    private static EnergyView exile$energy(EnergyView view, CompoundTag tag, String unit) {
        if (view != null && "FE".equals(unit)) {
            view.current = PhysicalUnits.stored(tag.getLong("Cur"));
            view.max = PhysicalUnits.stored(tag.getLong("Capacity"));
        }
        return view;
    }
}
