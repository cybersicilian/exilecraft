package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.Disguises;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class DiscreetPetMixin {
    @ModifyReturnValue(method = {"isSilent", "dampensVibrations"}, at = @At("RETURN"))
    private boolean exile$quiet(boolean original) {
        return original || Disguises.discreet((Entity) (Object) this);
    }
}
