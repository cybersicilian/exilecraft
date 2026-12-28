package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.budget.SwapInput;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Recipe-book completeness should not require constructing every stack of a populated tag.
 * Moonlight 3.8.5 returns its converted prefix if any conversion worked, otherwise the full input.
 * Either way a plain populated input stays populated. Preserve NeoForge's named empty-tag barrier.
 */
@Mixin(value = Ingredient.class, remap = false)
abstract class IngredientCheckMixin {
    @Inject(method = "hasNoItems", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void exile$populated(CallbackInfoReturnable<Boolean> result) {
        Ingredient input = (Ingredient) (Object) this;
        if (input.isCustom()) {
            var custom = input.getCustomIngredient();
            if (!(custom instanceof SwapInput swap) || !custom.getClass().getName().equals(
                    "net.mehvahdjukaar.moonlight.api.resources.recipe.platform.BlockTypeSwapIngredientImpl")) return;
            input = swap.exile$uncachedInput();
            if (input == null || input.isCustom()) return;
        }
        var values = input.getValues();
        if (values.length != 1) return;
        if (values[0] instanceof Ingredient.TagValue tag) {
            var entries = BuiltInRegistries.ITEM.getTag(tag.tag()).orElse(null);
            if (entries == null || entries.size() == 0) return;
            var first = entries.get(0).value();
            if (first != Items.AIR && first != Items.BARRIER) result.setReturnValue(false);
        } else if (values[0] instanceof Ingredient.ItemValue value) {
            var stack = value.item();
            if (!stack.isEmpty() && stack.getItem() != Items.BARRIER && stack.getComponentsPatch().isEmpty())
                result.setReturnValue(false);
        }
    }
}
