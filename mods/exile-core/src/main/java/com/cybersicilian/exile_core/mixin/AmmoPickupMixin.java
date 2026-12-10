package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_core.inventory.KindSlots;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ammo you gain tops up an ammo slot already holding it before it goes in the bag ({@link AmmoSlots#topUp}), and so
 * does anything a single-kind slot (an ore bag, a hod) already holds ({@link KindSlots#topUp}, #265). Picked-up
 * items and arrows both arrive through {@code Inventory.add(-1, stack)}, so this one hook covers both; adds aimed at a
 * given slot are left alone.
 */
@Mixin(Inventory.class)
abstract class AmmoPickupMixin {
    @Shadow @Final public net.minecraft.world.entity.player.Player player;

    @Shadow public abstract boolean add(int slot, ItemStack stack);

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void exile$ammoFirst(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> ci) {
        if (slot != -1) return;
        int moved = (AmmoSlots.installed() ? AmmoSlots.topUp(player, stack) : 0) + KindSlots.topUp(player, stack);
        if (moved == 0) return;
        // Something went to the ammo or kind slots: the rest goes to the bag (this re-enters, and finds the slots full),
        // and the add counts as done either way, so the item entity or arrow plays its pickup.
        if (!stack.isEmpty()) add(-1, stack);
        ci.setReturnValue(true);
    }
}
