package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * One cooking oil for every pan (#1650): {@code #kaleidoscope_cookery:oil} takes {@code #c:cooking_oil}, so Cultural
 * Delights' bottled oil greases Kaleidoscope's pot too. The pot eats one item from the hand ({@code onPlaceOil} shrinks
 * the stack) and gives no container back, so a bottled oil would lose its glass bottle; this hands back the oil's
 * crafting remainder, as Farmer's Delight's pot does. Kaleidoscope's own oil has none, so nothing changes for it.
 * Pseudo, {@code require = 0}: skipped without the mod.
 */
@Pseudo
@Mixin(targets = "com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.PotBlockEntity")
abstract class PotOilBottleMixin {
    @Inject(method = "onPlaceOil", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V", ordinal = 0))
    private void exile$bottleBack(Level level, LivingEntity user, ItemStack oil, CallbackInfoReturnable<Boolean> cir) {
        if (level.isClientSide || !oil.hasCraftingRemainingItem()) return;
        ItemStack back = oil.getCraftingRemainingItem().copy();
        if (user instanceof Player player) {
            if (player.hasInfiniteMaterials()) return;   // a creative hand is refilled after the use
            if (!player.getInventory().add(back)) player.drop(back, false);
        } else {
            user.spawnAtLocation(back);
        }
    }
}
