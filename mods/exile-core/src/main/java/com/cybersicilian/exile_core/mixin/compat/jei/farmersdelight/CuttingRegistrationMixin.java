package com.cybersicilian.exile_core.mixin.compat.jei.farmersdelight;

import com.cybersicilian.exile_core.compat.jei.CuttingToolOptions;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mezz.jei.api.registration.IRecipeRegistration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.integration.jei.JEIPlugin", remap = false)
abstract class CuttingRegistrationMixin {
    @WrapMethod(method = "registerRecipes(Lmezz/jei/api/registration/IRecipeRegistration;)V", remap = false, require = 0)
    private void exile$shareCuttingTools(IRecipeRegistration registration, Operation<Void> original) {
        CuttingToolOptions.duringRegistration(() -> original.call(registration));
    }
}
