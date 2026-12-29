package com.cybersicilian.exile_core.mixin.compat.bedspreads;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The stump spends one per occupied cell. A removable pattern must carry only the one banner spent. */
@Mixin(targets = "com.illusivesoulworks.bedspreads.common.recipe.AddPatternRecipe", remap = false)
abstract class BedspreadCountMixin {
    @ModifyReturnValue(method = "matches(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Z",
            at = @At("RETURN"), require = 1)
    private boolean exile$singleSpread(boolean matches, CraftingInput input) {
        if (!matches) return false;
        var decorated = ResourceLocation.parse("bedspreads:decorated_bed");
        for (int i = 0; i < input.size(); i++) {
            if (decorated.equals(BuiltInRegistries.ITEM.getKey(input.getItem(i).getItem()))) return false;
        }
        return true;
    }

    @ModifyExpressionValue(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"),
            require = 4)
    private ItemStack exile$onePerCell(ItemStack copy) {
        if (copy.getCount() > 1) copy.setCount(1);
        return copy;
    }
}
