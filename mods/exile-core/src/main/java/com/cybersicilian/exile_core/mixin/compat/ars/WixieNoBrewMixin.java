package com.cybersicilian.exile_core.mixin.compat.ars;

import com.cybersicilian.exile_core.compat.ars.WixieAssemblies;
import com.hollingsworth.arsnouveau.api.recipe.MultiRecipeWrapper;
import com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Wixie crafts but never brews (#1155): asked for a potion, its cauldron finds no recipe, as if none existed. Ars
 * has no config key for this; its cauldron brews vanilla potions from the world's brewing mixes, and the pack's effects
 * are Exile Core flasks (#63). Both the cauldron's right-click and its pedestal rotation ask this method.
 */
@Mixin(value = WixieCauldronTile.class, remap = false)
abstract class WixieNoBrewMixin {
    @Inject(method = "getRecipesForStack", at = @At("RETURN"), cancellable = true)
    private void exile$assemblies(ItemStack sample, CallbackInfoReturnable<MultiRecipeWrapper> cir) {
        if (!sample.isEmpty() && !sample.is(Items.POTION))
            cir.setReturnValue(WixieAssemblies.add((WixieCauldronTile) (Object) this, sample, cir.getReturnValue()));
    }

    @Inject(method = "getRecipesForStack", at = @At("HEAD"), cancellable = true)
    private void exile$noBrewing(ItemStack stack, CallbackInfoReturnable<MultiRecipeWrapper> cir) {
        if (stack.is(Items.POTION)) cir.setReturnValue(new MultiRecipeWrapper());
    }
}
