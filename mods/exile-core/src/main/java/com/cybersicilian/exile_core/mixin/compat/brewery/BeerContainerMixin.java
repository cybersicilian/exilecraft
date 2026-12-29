package com.cybersicilian.exile_core.mixin.compat.brewery;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Drinking returns the vessel used at the keg, spout and drain. The placeable flower mug keeps its own item. */
@Mixin(targets = "net.satisfy.brewery.core.item.DrinkBlockItem", remap = false)
abstract class BeerContainerMixin {
    @Inject(method = "getContainer", at = @At("RETURN"), cancellable = true)
    private static void exile$returnTankard(ItemStack drink, CallbackInfoReturnable<Item> result) {
        var items = BuiltInRegistries.ITEM;
        if (items.getKey(result.getReturnValue()).equals(ResourceLocation.parse("brewery:beer_mug"))) {
            items.getOptional(ResourceLocation.parse("brewinandchewin:tankard")).ifPresent(result::setReturnValue);
        }
    }
}
