package com.cybersicilian.exile_core.mixin.compat.jei.farmersdelight;

import com.cybersicilian.exile_core.compat.jei.CuttingToolOptions;
import java.util.stream.Stream;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ItemAbility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.crafting.ingredient.ItemAbilityIngredient", remap = false)
abstract class CuttingToolIngredientMixin {
    @Shadow public abstract ItemAbility getItemAbility();

    @Inject(method = "getItems()Ljava/util/stream/Stream;", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void exile$toolOptions(CallbackInfoReturnable<Stream<ItemStack>> cir) {
        // Subclasses can provide different options through dissolve().
        if (!getClass().getName().equals("vectorwing.farmersdelight.common.crafting.ingredient.ItemAbilityIngredient")) return;
        Stream<ItemStack> options = CuttingToolOptions.get(getItemAbility());
        if (options != null) cir.setReturnValue(options);
    }
}
