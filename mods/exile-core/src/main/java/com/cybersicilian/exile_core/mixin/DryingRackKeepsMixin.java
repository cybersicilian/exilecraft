package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.campfire.DryingRackTakes;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Twilight Forest's drying rack finishing an item: a drying recipe's result is fixed, so a rug dried from a pelt takes
 * the pelt's species here ({@link Pelts#dried}, #1236), and the product is marked fresh off the rack
 * ({@link DryingRackTakes#dried}: dried herbs pay the apothecary's Alchemy XP once, #1184). Pseudo and {@code require = 0}, as {@link DryingRackWeatherMixin}.
 */
@Pseudo
@Mixin(targets = "twilightforest.block.entity.DryingRackBlockEntity")
abstract class DryingRackKeepsMixin {
    @ModifyArg(method = "tick", require = 0, at = @At(value = "INVOKE",
            target = "Ltwilightforest/block/entity/DryingRackBlockEntity;setTheItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private static ItemStack exile$keepSpecies(ItemStack dried, @Local SingleRecipeInput input) {
        return DryingRackTakes.dried(Pelts.dried(input.item(), dried));
    }
}
