package com.cybersicilian.exile.compat.mixin.farmandcharm;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A Farm &amp; Charm stove (Candlelight's too) fits its three places to every stove recipe every tick, an empty stove as
 * well, and only then checks that as many places are filled as the recipe has ingredients (2.1% of the server thread in
 * a town, 17 Dec 2026). The count is checked first, so a stove with nothing in it plans nothing; the answer is the same.
 */
@Pseudo
@Mixin(targets = "net.satisfy.farm_and_charm.core.block.entity.StoveBlockEntity", remap = false)
public abstract class StoveRecipeCountMixin {
    /** The stove's ingredient places (its {@code INGREDIENT_SLOTS}). */
    private static final int FIRST = 1, LAST = 3;

    @Inject(method = "matchesInventory", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void exile_compat$countFirst(@Coerce Recipe<?> recipe, NonNullList<ItemStack> inventory, CallbackInfoReturnable<Boolean> cir) {
        int filled = 0;
        for (int slot = FIRST; slot <= LAST; slot++) if (!inventory.get(slot).isEmpty()) filled++;
        if (filled != recipe.getIngredients().size()) cir.setReturnValue(false);
    }
}
