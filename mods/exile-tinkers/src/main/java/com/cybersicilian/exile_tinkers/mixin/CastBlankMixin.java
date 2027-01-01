package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.forge.CastBlank;
import com.cybersicilian.exile_tinkers.forge.WorkshopShapes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.recipe.casting.ICastingContainer;
import slimeknights.tconstruct.library.recipe.casting.material.AbstractMaterialCastingRecipe;
import slimeknights.tconstruct.library.recipe.casting.material.MaterialCastingRecipe;

/**
 * The smeltery casts a rough blank (#301): a part poured in a forging metal comes off the casting table or basin as a
 * blank for the anvil ({@link CastBlank}), not a finished part. Every part cast goes through this one recipe class, so
 * the gate covers every cast (sand, red sand and gold) without touching the recipes; recipe viewers still show the part.
 */
@Mixin(value = MaterialCastingRecipe.class, remap = false)
abstract class CastBlankMixin {
    // Run before any fluid is accepted. Use the same assembly path for simulation and execution.
    @Inject(method = "matches(Lslimeknights/tconstruct/library/recipe/casting/ICastingContainer;Lnet/minecraft/world/level/Level;)Z",
            at = @At("RETURN"), cancellable = true)
    private void exile_tinkers$checkBlank(ICastingContainer inv, Level level, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        var recipe = (MaterialCastingRecipe) (Object) this;
        ItemStack sample = recipe.assemble(inv, level.registryAccess());
        if (sample.isEmpty() || !WorkshopShapes.permits(inv, sample)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "assemble(Lslimeknights/tconstruct/library/recipe/casting/ICastingContainer;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"), cancellable = true)
    private void exile_tinkers$castsABlank(ICastingContainer inv, HolderLookup.Provider registries,
                                           CallbackInfoReturnable<ItemStack> cir) {
        int mb = ((AbstractMaterialCastingRecipe) (Object) this).getFluidAmount(inv);
        cir.setReturnValue(CastBlank.of(cir.getReturnValue(), mb));
    }
}
